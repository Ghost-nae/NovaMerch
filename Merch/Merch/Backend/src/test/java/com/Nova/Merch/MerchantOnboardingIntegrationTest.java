package com.Nova.Merch;

import com.Nova.Merch.Access.Entity.PlatformRoleAssignment;
import com.Nova.Merch.Access.Entity.TenantMembership;
import com.Nova.Merch.Access.Model.PlatformRole;
import com.Nova.Merch.Access.Repository.PlatformRoleAssignmentRepository;
import com.Nova.Merch.Access.Repository.TenantMembershipRepository;
import com.Nova.Merch.Identity.Entity.Identity;
import com.Nova.Merch.Identity.Entity.MerchantAccountSetupToken;
import com.Nova.Merch.Identity.Repository.IdentityRepository;
import com.Nova.Merch.Identity.Repository.MerchantAccountSetupTokenRepository;
import com.Nova.Merch.Notification.Model.EmailOutboxStatus;
import com.Nova.Merch.Notification.Repository.EmailOutboxRepository;
import com.Nova.Merch.Identity.Model.IdentityStatus;
import com.Nova.Merch.Onboarding.DTO.MerchantOnboardingRequest;
import com.Nova.Merch.Onboarding.DTO.MerchantOnboardingResponse;
import com.Nova.Merch.Onboarding.Service.MerchantOnboardingService;
import com.Nova.Merch.Store.Repository.StoreConfigurationRepository;
import com.Nova.Merch.Store.Repository.StoreFeaturesRepository;
import com.Nova.Merch.Store.Repository.StoreRepository;
import com.Nova.Merch.Store.Repository.StoreSettingsRepository;
import com.Nova.Merch.Store.Repository.StoreThemeRepository;
import com.Nova.Merch.Tenant.Model.TenantStatus;
import com.Nova.Merch.Tenant.Repository.TenantConfigurationRepository;
import com.Nova.Merch.Tenant.Repository.TenantRepository;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.authentication.TestingAuthenticationToken;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.time.Instant;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

@SpringBootTest(properties = "onboarding.encryption-key=AAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAA=")
@Import(TestcontainersConfiguration.class)
class MerchantOnboardingIntegrationTest {

    @Autowired private MerchantOnboardingService onboardingService;
    @Autowired private IdentityRepository identityRepository;
    @Autowired private PlatformRoleAssignmentRepository platformRoleRepository;
    @Autowired private TenantMembershipRepository membershipRepository;
    @Autowired private TenantRepository tenantRepository;
    @Autowired private TenantConfigurationRepository tenantConfigurationRepository;
    @Autowired private StoreRepository storeRepository;
    @Autowired private StoreConfigurationRepository storeConfigurationRepository;
    @Autowired private StoreSettingsRepository storeSettingsRepository;
    @Autowired private StoreFeaturesRepository storeFeaturesRepository;
    @Autowired private StoreThemeRepository storeThemeRepository;
    @Autowired private MerchantAccountSetupTokenRepository tokenRepository;
    @Autowired private EmailOutboxRepository emailOutboxRepository;
    @Autowired private PasswordEncoder passwordEncoder;

    @AfterEach
    void clearSecurityContext() {
        SecurityContextHolder.clearContext();
    }

    @Test
    void shouldProvisionTenantStoreMerchantAndOneTimeSetupToken() {
        String unique = UUID.randomUUID().toString();
        String operatorEmail = "platform-owner-" + unique + "@example.com";
        String merchantEmail = "merchant-" + unique + "@example.com";

        // Create an active platform operator for the authenticated request.
        Identity operator = new Identity(
                operatorEmail,
                passwordEncoder.encode("TestOnly-Platform-Password-123!")
        );
        operator.setStatus(IdentityStatus.ACTIVE);
        operator.setEmailVerified(true);
        operator = identityRepository.saveAndFlush(operator);

        platformRoleRepository.saveAndFlush(
                new PlatformRoleAssignment(operator, PlatformRole.PLATFORM_OWNER)
        );

        Jwt jwt = Jwt.withTokenValue("merchant-onboarding-integration-test")
                .header("alg", "none")
                .subject(operator.getId().toString())
                .issuedAt(Instant.now())
                .expiresAt(Instant.now().plusSeconds(300))
                .build();
        SecurityContextHolder.getContext().setAuthentication(
                new TestingAuthenticationToken(jwt, null, "ROLE_PLATFORM_OPERATOR")
        );

        MerchantOnboardingRequest request = new MerchantOnboardingRequest(
                "Integration Tenant " + unique,
                "integration-" + unique,
                "Main Store " + unique,
                "main-" + unique,
                merchantEmail
        );

        MerchantOnboardingResponse response =
                onboardingService.onboardMerchant(request);

        assertNotNull(response.tenantId());
        assertNotNull(response.storeId());
        assertNotNull(response.merchantIdentityId());
        assertNotNull(response.membershipId());
        assertEquals(EmailOutboxStatus.PENDING, response.invitationStatus());
        assertTrue(response.setupTokenExpiresAt().isAfter(Instant.now()));

        var tenant = tenantRepository.findById(response.tenantId()).orElseThrow();
        assertEquals(TenantStatus.ACTIVE, tenant.getStatus());
        assertTrue(tenantConfigurationRepository.existsByTenant_Id(tenant.getId()));

        assertTrue(storeRepository.existsById(response.storeId()));
        assertTrue(storeConfigurationRepository.existsByStore_Id(response.storeId()));
        assertTrue(storeSettingsRepository.existsByStore_Id(response.storeId()));
        assertTrue(storeFeaturesRepository.existsByStore_Id(response.storeId()));
        assertTrue(storeThemeRepository.existsByStore_Id(response.storeId()));

        Identity merchant = identityRepository.findByEmail(merchantEmail).orElseThrow();
        assertEquals(IdentityStatus.PENDING_VERIFICATION, merchant.getStatus());
        assertFalse(merchant.isEmailVerified());

        TenantMembership membership = membershipRepository
                .findByIdentity_IdAndTenant_Id(merchant.getId(), tenant.getId())
                .orElseThrow();
        assertEquals(response.membershipId(), membership.getId());

        var invitation = emailOutboxRepository
                .findByIdempotencyKey("merchant-invitation:" + response.membershipId())
                .orElseThrow();
        assertEquals(EmailOutboxStatus.PENDING, invitation.getStatus());
        assertEquals(merchantEmail, invitation.getRecipient());
        assertFalse(invitation.getEncryptedPayload().contains(merchantEmail));
        assertTrue(invitation.getEncryptedPayload().length() > 40);
        assertTrue(tokenRepository.count() > 0);
    }

    @Test
    void shouldRejectOnboardingWhenMerchantEmailAlreadyExists() {
        String unique = UUID.randomUUID().toString();
        String operatorEmail = "platform-admin-" + unique + "@example.com";
        String merchantEmail = "existing-merchant-" + unique + "@example.com";

        Identity operator = new Identity(
                operatorEmail,
                passwordEncoder.encode("TestOnly-Platform-Password-123!")
        );
        operator.setStatus(IdentityStatus.ACTIVE);
        operator.setEmailVerified(true);
        operator = identityRepository.saveAndFlush(operator);
        platformRoleRepository.saveAndFlush(
                new PlatformRoleAssignment(operator, PlatformRole.PLATFORM_ADMIN)
        );

        Identity existingMerchant = identityRepository.saveAndFlush(
                new Identity(merchantEmail, "existing-password-hash")
        );

        Jwt jwt = Jwt.withTokenValue("merchant-onboarding-duplicate-test")
                .header("alg", "none")
                .subject(operator.getId().toString())
                .issuedAt(Instant.now())
                .expiresAt(Instant.now().plusSeconds(300))
                .build();
        SecurityContextHolder.getContext().setAuthentication(
                new TestingAuthenticationToken(jwt, null, "ROLE_PLATFORM_OPERATOR")
        );

        MerchantOnboardingRequest request = new MerchantOnboardingRequest(
                "Duplicate Tenant " + unique,
                "duplicate-" + unique,
                "Duplicate Store " + unique,
                "duplicate-" + unique,
                merchantEmail
        );

        assertThrows(
                org.springframework.web.server.ResponseStatusException.class,
                () -> onboardingService.onboardMerchant(request)
        );

        assertTrue(identityRepository.findById(existingMerchant.getId()).isPresent());
        assertFalse(tenantRepository.existsByCode("duplicate-" + unique));
    }
}
