package com.Nova.Merch.Identity.DTO;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record AcceptTenantInvitationRequest(
        @NotBlank
        @Size(max = 128)
        String token
) {}
