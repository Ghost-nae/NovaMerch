package com.Nova.Merch.Onboarding.Service;

import com.Nova.Merch.Access.Entity.TenantMembership;
import com.Nova.Merch.Access.Model.PlatformRole;
import com.Nova.Merch.Access.Model.TenantRole;
import com.Nova.Merch.Access.Repository.TenantMembershipRepository;
import com.Nova.Merch.Access.Service.AuthorizationService;
import com.Nova.Merch.Identity.Entity.Identity;
import com.Nova.Merch.Identity.Entity.MerchantAccountSetupToken;
import com.Nova.Merch.Identity.Model.IdentityStatus;
import com.Nova.Merch.Identity.Repository.IdentityRepository;
import com.Nova.Merch.Identity.Repository.MerchantAccountSetupTokenRepository;
import com.Nova.Merch.Identity.Service.AccountSetupTokenService;
import com.Nova.Merch.Notification.Model.EmailOutboxStatus;
import com.Nova.Merch.Notification.Service.EmailOutboxService;
import com.Nova.Merch.Onboarding.DTO.ExistingMerchantInvitationResponse;
import com.Nova.Merch.Onboarding.DTO.InviteExistingMerchantRequest;
import com.Nova.Merch.Tenant.Entity.Tenant;
import com.Nova.Merch.Tenant.Model.TenantStatus;
import com.Nova.Merch.Tenant.Repository.TenantRepository;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.util.Locale;

@Service
public class ExistingMerchantInvitationService {

    private final AuthorizationService authorizationService;
    private final TenantRepository tenantRepository;
    private final IdentityRepository identityRepository;
    private final TenantMembershipRepository membershipRepository;
    private final AccountSetupTokenService tokenService;
    private final MerchantAccountSetupTokenRepository tokenRepository;
    private final EmailOutboxService emailOutboxService;

    public ExistingMerchantInvitationService(
            AuthorizationService authorizationService,
            TenantRepository tenantRepository,
            IdentityRepository identityRepository,
            TenantMembershipRepository membershipRepository,
            AccountSetupTokenService tokenService,
            MerchantAccountSetupTokenRepository tokenRepository,
            EmailOutboxService emailOutboxService
    ) {
        this.authorizationService = authorizationService;
        this.tenantRepository = tenantRepository;
        this.identityRepository = identityRepository;
        this.membershipRepository = membershipRepository;
        this.tokenService = tokenService;
        this.tokenRepository = tokenRepository;
        this.emailOutboxService = emailOutboxService;
    }

    @Transactional
    public ExistingMerchantInvitationResponse invite(
            java.util.UUID tenantId,
            InviteExistingMerchantRequest request
    ) {
        authorizationService.requireTenantRole(
                tenantId, TenantRole.TENANT_OWNER, TenantRole.TENANT_ADMIN
        );

        Tenant tenant = tenantRepository.findByIdForUpdate(tenantId)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND, "Tenant not found"
                ));
        if (tenant.getStatus() != TenantStatus.ACTIVE) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Tenant is not active");
        }

        String email = request.email().trim().toLowerCase(Locale.ROOT);
        Identity identity = identityRepository.findByEmail(email)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND,
                        "No existing NovaMerch account was found for this email"
                ));

        if (identity.getStatus() != IdentityStatus.ACTIVE || !identity.isEmailVerified()) {
            throw new ResponseStatusException(
                    HttpStatus.CONFLICT,
                    "The existing account is not eligible for a tenant invitation"
            );
        }

        if (request.role() == TenantRole.TENANT_OWNER) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Tenant owner role cannot be assigned through an invitation"
            );
        }

        if (membershipRepository.existsByIdentity_IdAndTenant_Id(identity.getId(), tenantId)) {
            throw new ResponseStatusException(
                    HttpStatus.CONFLICT,
                    "This user already has a membership for the tenant"
            );
        }

        TenantMembership membership = membershipRepository.saveAndFlush(
                new TenantMembership(identity, tenant, request.role())
        );

        String rawToken = tokenService.createInvitationToken(identity, membership);
        MerchantAccountSetupToken persistedToken = tokenRepository
                .findByTokenHash(tokenService.hashToken(rawToken))
                .orElseThrow(() -> new IllegalStateException("Invitation token was not persisted"));

        emailOutboxService.enqueueMerchantInvitation(
                email, rawToken, membership.getId()
        );

        return new ExistingMerchantInvitationResponse(
                identity.getId(),
                membership.getId(),
                email,
                EmailOutboxStatus.PENDING,
                persistedToken.getExpiresAt()
        );
    }
}
