package com.Nova.Merch.Onboarding.DTO;

import com.Nova.Merch.Access.Model.TenantRole;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record InviteExistingMerchantRequest(
        @NotBlank
        @Email
        @Size(max = 255)
        String email,

        @NotNull
        TenantRole role
) {}
