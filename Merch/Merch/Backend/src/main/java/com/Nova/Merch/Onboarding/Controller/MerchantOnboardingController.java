package com.Nova.Merch.Onboarding.Controller;

import com.Nova.Merch.Onboarding.DTO.MerchantOnboardingRequest;
import com.Nova.Merch.Onboarding.DTO.MerchantOnboardingResponse;
import com.Nova.Merch.Onboarding.Service.MerchantOnboardingService;

import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/v1/platform/merchant-onboardings")
public class MerchantOnboardingController {

    private final MerchantOnboardingService merchantOnboardingService;

    public MerchantOnboardingController(
            MerchantOnboardingService merchantOnboardingService
    ) {
        this.merchantOnboardingService = merchantOnboardingService;
    }

    @PostMapping
    public ResponseEntity<MerchantOnboardingResponse> onboardMerchant(
            @Valid @RequestBody MerchantOnboardingRequest request
    ) {
        MerchantOnboardingResponse response =
                merchantOnboardingService.onboardMerchant(request);

        return ResponseEntity
                .status(HttpStatus.CREATED)
                .body(response);
    }
}
