package com.Nova.Merch.Identity.Controller;

import com.Nova.Merch.Identity.DTO.CompleteMerchantSetupRequest;
import com.Nova.Merch.Identity.DTO.MerchantAccountSetupResponse;
import com.Nova.Merch.Identity.Service.MerchantAccountActivationService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/v1/merchant-account-setup")
public class MerchantAccountSetupController {

    private final MerchantAccountActivationService activationService;

    public MerchantAccountSetupController(
            MerchantAccountActivationService activationService
    ) {
        this.activationService = activationService;
    }

    @PostMapping("/complete")
    public ResponseEntity<MerchantAccountSetupResponse> completeSetup(
            @Valid @RequestBody CompleteMerchantSetupRequest request
    ) {
        try {
            activationService.completeSetup(request);
            return ResponseEntity.ok(
                    new MerchantAccountSetupResponse(
                            "Merchant account activated successfully"
                    )
            );
        } catch (IllegalArgumentException | IllegalStateException exception) {
            return ResponseEntity.status(HttpStatus.BAD_REQUEST).body(
                    new MerchantAccountSetupResponse(
                            "The setup link is invalid, expired, or no longer eligible for activation"
                    )
            );
        }
    }
}
