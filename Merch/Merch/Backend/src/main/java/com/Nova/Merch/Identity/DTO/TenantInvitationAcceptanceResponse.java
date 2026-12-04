package com.Nova.Merch.Identity.DTO;

import java.util.UUID;

public record TenantInvitationAcceptanceResponse(
        String message,
        UUID tenantMembershipId
) {}
