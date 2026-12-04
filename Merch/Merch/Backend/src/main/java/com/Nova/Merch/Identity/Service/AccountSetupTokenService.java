package com.Nova.Merch.Identity.Service;

import com.Nova.Merch.Access.Entity.TenantMembership;
import com.Nova.Merch.Access.Model.TenantMembershipStatus;
import com.Nova.Merch.Access.Repository.TenantMembershipRepository;
import com.Nova.Merch.Identity.Entity.Identity;
import com.Nova.Merch.Identity.Entity.MerchantAccountSetupToken;
import com.Nova.Merch.Identity.Model.IdentityStatus;
import com.Nova.Merch.Identity.Repository.IdentityRepository;
import com.Nova.Merch.Identity.Repository.MerchantAccountSetupTokenRepository;
import com.Nova.Merch.Tenant.Entity.Tenant;
import com.Nova.Merch.Tenant.Model.TenantStatus;
import com.Nova.Merch.Tenant.Repository.TenantRepository;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.Base64;
import java.util.HexFormat;

@Service
public class AccountSetupTokenService {

    private final MerchantAccountSetupTokenRepository tokenRepository;
    private final IdentityRepository identityRepository;
    private final TenantMembershipRepository membershipRepository;
    private final TenantRepository tenantRepository;

    private final SecureRandom secureRandom = new SecureRandom();

    public AccountSetupTokenService(
            MerchantAccountSetupTokenRepository tokenRepository,
            IdentityRepository identityRepository,
            TenantMembershipRepository membershipRepository,
            TenantRepository tenantRepository
    ) {
        this.tokenRepository = tokenRepository;
        this.identityRepository = identityRepository;
        this.membershipRepository = membershipRepository;
        this.tenantRepository = tenantRepository;
    }

    @Transactional
    public String createToken(
            Identity identity,
            TenantMembership tenantMembership
    ) {

        // Step 1: Lock the merchant identity.
        Identity lockedIdentity = identityRepository
                .findByIdForUpdate(identity.getId())
                .orElseThrow(() ->
                        new IllegalStateException(
                                "Merchant identity not found"
                        )
                );

        // Step 2: Validate identity eligibility.
        if (lockedIdentity.getStatus() != IdentityStatus.PENDING_VERIFICATION
                || lockedIdentity.isEmailVerified()) {
            throw new IllegalStateException(
                    "Merchant identity is not eligible for initial setup"
            );
        }

        // Step 3: Lock the tenant membership.
        TenantMembership lockedMembership = membershipRepository
                .findByIdForUpdate(tenantMembership.getId())
                .orElseThrow(() ->
                        new IllegalStateException(
                                "Merchant membership not found"
                        )
                );

        // Step 4: Validate membership ownership.
        if (!lockedMembership.getIdentity().getId()
                .equals(lockedIdentity.getId())) {
            throw new IllegalStateException(
                    "Merchant membership does not belong to identity"
            );
        }

        // Step 5: Validate membership status.
        if (lockedMembership.getStatus() != TenantMembershipStatus.INVITED) {
            throw new IllegalStateException(
                    "Merchant membership is not eligible for setup"
            );
        }

        // Step 6: Lock the tenant.
        Tenant tenant = tenantRepository
                .findByIdForUpdate(lockedMembership.getTenant().getId())
                .orElseThrow(() ->
                        new IllegalStateException(
                                "Merchant tenant not found"
                        )
                );

        // Step 7: Validate tenant status.
        if (tenant.getStatus() != TenantStatus.ACTIVE) {
            throw new IllegalStateException(
                    "Merchant tenant is not active"
            );
        }

        // Step 8: Revoke previous unused setup tokens.
        tokenRepository
                .findUnusedByMembershipIdForUpdate(
                        lockedMembership.getId()
                )
                .forEach(MerchantAccountSetupToken::revoke);

        // Step 9: Generate a secure random token.
        byte[] randomBytes = new byte[32];
        secureRandom.nextBytes(randomBytes);

        String rawToken = Base64.getUrlEncoder()
                .withoutPadding()
                .encodeToString(randomBytes);

        // Step 10: Hash the token before persistence.
        String tokenHash = hashToken(rawToken);

        // Step 11: Create the replacement setup token.
        MerchantAccountSetupToken setupToken =
                new MerchantAccountSetupToken(
                        lockedIdentity,
                        lockedMembership,
                        tokenHash,
                        Instant.now().plus(24, ChronoUnit.HOURS)
                );

        // Step 12: Persist the setup token.
        tokenRepository.save(setupToken);

        // Return the raw token for secure invitation delivery.
        return rawToken;
    }


    /**
     * Creates a membership invitation token for an identity that already has
     * an active, verified NovaMerch account. This never changes credentials
     * or the identity's global status.
     */
    @Transactional
    public String createInvitationToken(
            Identity identity,
            TenantMembership tenantMembership
    ) {
        Identity lockedIdentity = identityRepository
                .findByIdForUpdate(identity.getId())
                .orElseThrow(() -> new IllegalStateException("Identity not found"));

        if (lockedIdentity.getStatus() != IdentityStatus.ACTIVE
                || !lockedIdentity.isEmailVerified()) {
            throw new IllegalStateException(
                    "Existing identity is not eligible for a tenant invitation"
            );
        }

        TenantMembership lockedMembership = membershipRepository
                .findByIdForUpdate(tenantMembership.getId())
                .orElseThrow(() -> new IllegalStateException("Membership not found"));

        if (!lockedMembership.getIdentity().getId().equals(lockedIdentity.getId())
                || lockedMembership.getStatus() != TenantMembershipStatus.INVITED) {
            throw new IllegalStateException("Membership is not eligible for invitation");
        }

        Tenant tenant = tenantRepository
                .findByIdForUpdate(lockedMembership.getTenant().getId())
                .orElseThrow(() -> new IllegalStateException("Tenant not found"));

        if (tenant.getStatus() != TenantStatus.ACTIVE) {
            throw new IllegalStateException("Tenant is not active");
        }

        tokenRepository.findUnusedByMembershipIdForUpdate(lockedMembership.getId())
                .forEach(MerchantAccountSetupToken::revoke);

        byte[] randomBytes = new byte[32];
        secureRandom.nextBytes(randomBytes);
        String rawToken = Base64.getUrlEncoder()
                .withoutPadding()
                .encodeToString(randomBytes);

        tokenRepository.save(new MerchantAccountSetupToken(
                lockedIdentity,
                lockedMembership,
                hashToken(rawToken),
                Instant.now().plus(24, ChronoUnit.HOURS)
        ));

        return rawToken;
    }

    public String hashToken(String rawToken) {
        try {
            MessageDigest digest =
                    MessageDigest.getInstance("SHA-256");

            byte[] hash = digest.digest(
                    rawToken.getBytes(StandardCharsets.UTF_8)
            );

            return HexFormat.of().formatHex(hash);

        } catch (NoSuchAlgorithmException exception) {
            throw new IllegalStateException(
                    "SHA-256 is unavailable",
                    exception
            );
        }
    }
}
