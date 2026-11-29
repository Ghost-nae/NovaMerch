package com.Nova.Merch.Onboarding.Service;

import com.Nova.Merch.Access.Entity.TenantMembership;
import com.Nova.Merch.Access.Model.PlatformRole;
import com.Nova.Merch.Access.Model.TenantRole;
import com.Nova.Merch.Access.Repository.TenantMembershipRepository;
import com.Nova.Merch.Access.Service.AuthorizationService;
import com.Nova.Merch.Identity.Entity.Identity;
import com.Nova.Merch.Identity.Entity.MerchantAccountSetupToken;
import com.Nova.Merch.Identity.Repository.IdentityRepository;
import com.Nova.Merch.Identity.Repository.MerchantAccountSetupTokenRepository;
import com.Nova.Merch.Identity.Service.AccountSetupTokenService;
import com.Nova.Merch.Notification.Model.EmailOutboxStatus;
import com.Nova.Merch.Notification.Service.EmailOutboxService;
import com.Nova.Merch.Onboarding.DTO.MerchantOnboardingRequest;
import com.Nova.Merch.Onboarding.DTO.MerchantOnboardingResponse;
import com.Nova.Merch.Store.DTO.CreateStoreRequest;
import com.Nova.Merch.Store.Entity.Store;
import com.Nova.Merch.Store.Service.StoreProvisioningService;
import com.Nova.Merch.Tenant.DTO.CreateTenantRequest;
import com.Nova.Merch.Tenant.Entity.Tenant;
import com.Nova.Merch.Tenant.Service.TenantActivationService;
import com.Nova.Merch.Tenant.Service.TenantProvisioningService;

import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.security.SecureRandom;
import java.util.Base64;
import java.util.Locale;

@Service
public class MerchantOnboardingService {

    private final AuthorizationService authorizationService;
    private final TenantProvisioningService tenantProvisioningService;
    private final TenantActivationService tenantActivationService;
    private final StoreProvisioningService storeProvisioningService;
    private final IdentityRepository identityRepository;
    private final TenantMembershipRepository membershipRepository;
    private final AccountSetupTokenService tokenService;
    private final MerchantAccountSetupTokenRepository tokenRepository;
    private final EmailOutboxService emailOutboxService;
    private final PasswordEncoder passwordEncoder;

    private final SecureRandom secureRandom = new SecureRandom();

    public MerchantOnboardingService(
            AuthorizationService authorizationService,
            TenantProvisioningService tenantProvisioningService,
            TenantActivationService tenantActivationService,
            StoreProvisioningService storeProvisioningService,
            IdentityRepository identityRepository,
            TenantMembershipRepository membershipRepository,
            AccountSetupTokenService tokenService,
            MerchantAccountSetupTokenRepository tokenRepository,
            EmailOutboxService emailOutboxService,
            PasswordEncoder passwordEncoder
    ) {
        this.authorizationService = authorizationService;
        this.tenantProvisioningService = tenantProvisioningService;
        this.tenantActivationService = tenantActivationService;
        this.storeProvisioningService = storeProvisioningService;
        this.identityRepository = identityRepository;
        this.membershipRepository = membershipRepository;
        this.tokenService = tokenService;
        this.tokenRepository = tokenRepository;
        this.emailOutboxService = emailOutboxService;
        this.passwordEncoder = passwordEncoder;
    }

    @Transactional
    public MerchantOnboardingResponse onboardMerchant(
            MerchantOnboardingRequest request
    ) {
        authorizationService.requirePlatformRole(
                PlatformRole.PLATFORM_OWNER,
                PlatformRole.PLATFORM_ADMIN
        );

        String merchantEmail = request.merchantEmail()
                .trim()
                .toLowerCase(Locale.ROOT);

        if (identityRepository.existsByEmail(merchantEmail)) {
            throw new ResponseStatusException(
                    HttpStatus.CONFLICT,
                    "An identity with this email already exists"
            );
        }

        // Tenant, store, identity, membership, setup token and outbox event
        // are committed together. A failure in any step rolls everything back.
        Tenant tenant = tenantProvisioningService.provisionTenant(
                new CreateTenantRequest(request.tenantName(), request.tenantCode())
        );
        tenant = tenantActivationService.activateTenant(tenant.getId());

        Store store = storeProvisioningService.provisionStore(
                tenant.getId(),
                new CreateStoreRequest(request.storeName(), request.storeCode())
        );

        // The merchant chooses their real password during initial setup.
        byte[] temporarySecret = new byte[48];
        secureRandom.nextBytes(temporarySecret);
        String temporaryPassword = Base64.getUrlEncoder()
                .withoutPadding()
                .encodeToString(temporarySecret);

        Identity identity = identityRepository.saveAndFlush(new Identity(
                merchantEmail,
                passwordEncoder.encode(temporaryPassword)
        ));

        TenantMembership membership = membershipRepository.saveAndFlush(
                new TenantMembership(identity, tenant, TenantRole.TENANT_OWNER)
        );

        String rawSetupToken = tokenService.createToken(identity, membership);
        String tokenHash = tokenService.hashToken(rawSetupToken);

        MerchantAccountSetupToken persistedToken = tokenRepository
                .findByTokenHash(tokenHash)
                .orElseThrow(() -> new IllegalStateException(
                        "Merchant setup token was not persisted"
                ));

        // The raw token is encrypted before persistence and never returned
        // by this API. The outbox row shares this transaction.
        emailOutboxService.enqueueMerchantInvitation(
                merchantEmail,
                rawSetupToken,
                membership.getId()
        );

        return MerchantOnboardingResponse.from(
                tenant,
                store,
                identity.getId(),
                identity.getEmail(),
                membership.getId(),
                EmailOutboxStatus.PENDING,
                persistedToken.getExpiresAt()
        );
    }
}
