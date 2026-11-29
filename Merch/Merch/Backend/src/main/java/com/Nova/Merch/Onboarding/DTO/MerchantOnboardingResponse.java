package com.Nova.Merch.Onboarding.DTO;

import com.Nova.Merch.Notification.Model.EmailOutboxStatus;
import com.Nova.Merch.Store.Entity.Store;
import com.Nova.Merch.Tenant.Entity.Tenant;

import java.time.Instant;
import java.util.UUID;

public record MerchantOnboardingResponse(
        UUID tenantId,
        String tenantName,
        String tenantCode,
        UUID storeId,
        String storeName,
        String storeCode,
        UUID merchantIdentityId,
        String merchantEmail,
        UUID membershipId,
        EmailOutboxStatus invitationStatus,
        Instant setupTokenExpiresAt
) {
    public static MerchantOnboardingResponse from(
            Tenant tenant,
            Store store,
            UUID merchantIdentityId,
            String merchantEmail,
            UUID membershipId,
            EmailOutboxStatus invitationStatus,
            Instant setupTokenExpiresAt
    ) {
        return new MerchantOnboardingResponse(
                tenant.getId(),
                tenant.getName(),
                tenant.getCode(),
                store.getId(),
                store.getName(),
                store.getCode(),
                merchantIdentityId,
                merchantEmail,
                membershipId,
                invitationStatus,
                setupTokenExpiresAt
        );
    }
}
