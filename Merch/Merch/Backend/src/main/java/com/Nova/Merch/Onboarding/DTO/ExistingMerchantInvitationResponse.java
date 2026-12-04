package com.Nova.Merch.Onboarding.DTO;

import com.Nova.Merch.Notification.Model.EmailOutboxStatus;

import java.time.Instant;
import java.util.UUID;

public record ExistingMerchantInvitationResponse(
        UUID identityId,
        UUID membershipId,
        String email,
        EmailOutboxStatus invitationStatus,
        Instant tokenExpiresAt
) {}
