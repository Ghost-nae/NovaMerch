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
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.UUID;

@Service
public class ExistingTenantInvitationAcceptanceService {

    private final MerchantAccountSetupTokenRepository tokenRepository;
    private final AccountSetupTokenService tokenService;
    private final IdentityRepository identityRepository;
    private final TenantMembershipRepository membershipRepository;
    private final TenantRepository tenantRepository;

    public ExistingTenantInvitationAcceptanceService(
            MerchantAccountSetupTokenRepository tokenRepository,
            AccountSetupTokenService tokenService,
            IdentityRepository identityRepository,
            TenantMembershipRepository membershipRepository,
            TenantRepository tenantRepository
    ) {
        this.tokenRepository = tokenRepository;
        this.tokenService = tokenService;
        this.identityRepository = identityRepository;
        this.membershipRepository = membershipRepository;
        this.tenantRepository = tenantRepository;
    }

    @Transactional
    public UUID acceptInvitation(String rawToken, UUID authenticatedIdentityId) {
        String tokenHash = tokenService.hashToken(rawToken);

        MerchantAccountSetupToken reference = tokenRepository.findByTokenHash(tokenHash)
                .orElseThrow(() -> new IllegalArgumentException("Invalid invitation"));

        Identity identity = identityRepository.findByIdForUpdate(reference.getIdentity().getId())
                .orElseThrow(() -> new IllegalArgumentException("Invalid invitation"));

        if (!identity.getId().equals(authenticatedIdentityId)) {
            throw new AccessDeniedException("Invitation belongs to another account");
        }

        TenantMembership membership = membershipRepository
                .findByIdForUpdate(reference.getTenantMembership().getId())
                .orElseThrow(() -> new IllegalArgumentException("Invalid invitation"));

        Tenant tenant = tenantRepository.findByIdForUpdate(membership.getTenant().getId())
                .orElseThrow(() -> new IllegalArgumentException("Invalid invitation"));

        MerchantAccountSetupToken token = tokenRepository.findByTokenHashForUpdate(tokenHash)
                .orElseThrow(() -> new IllegalArgumentException("Invalid invitation"));

        if (!token.isValid()
                || !token.getIdentity().getId().equals(identity.getId())
                || !token.getTenantMembership().getId().equals(membership.getId())
                || !membership.getIdentity().getId().equals(identity.getId())
                || identity.getStatus() != IdentityStatus.ACTIVE
                || !identity.isEmailVerified()
                || membership.getStatus() != TenantMembershipStatus.INVITED
                || tenant.getStatus() != TenantStatus.ACTIVE) {
            throw new IllegalArgumentException("Invalid, expired, or ineligible invitation");
        }

        membership.setStatus(TenantMembershipStatus.ACTIVE);
        token.markAsUsed();
        return membership.getId();
    }
}
