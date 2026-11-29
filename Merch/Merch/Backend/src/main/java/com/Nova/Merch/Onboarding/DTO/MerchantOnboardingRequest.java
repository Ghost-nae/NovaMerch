package com.Nova.Merch.Onboarding.DTO;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

public record MerchantOnboardingRequest(

        @NotBlank
        @Size(max = 150)
        String tenantName,

        @NotBlank
        @Size(max = 50)
        @Pattern(
                regexp = "^[a-z0-9]+(?:-[a-z0-9]+)*$",
                message = "Tenant code must contain lowercase letters, numbers or hyphens"
        )
        String tenantCode,

        @NotBlank
        @Size(max = 150)
        String storeName,

        @NotBlank
        @Size(max = 50)
        @Pattern(
                regexp = "^[a-z0-9]+(?:-[a-z0-9]+)*$",
                message = "Store code must contain lowercase letters, numbers or hyphens"
        )
        String storeCode,

        @NotBlank
        @Email
        @Size(max = 255)
        String merchantEmail

) {
}
