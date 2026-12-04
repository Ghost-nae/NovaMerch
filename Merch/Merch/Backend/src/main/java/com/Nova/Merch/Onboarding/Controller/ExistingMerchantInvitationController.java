package com.Nova.Merch.Onboarding.Controller;

import com.Nova.Merch.Onboarding.DTO.ExistingMerchantInvitationResponse;
import com.Nova.Merch.Onboarding.DTO.InviteExistingMerchantRequest;
import com.Nova.Merch.Onboarding.Service.ExistingMerchantInvitationService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.UUID;

@RestController
@RequestMapping("/api/v1/tenants/{tenantId}/invitations")
public class ExistingMerchantInvitationController {

    private final ExistingMerchantInvitationService invitationService;

    public ExistingMerchantInvitationController(
            ExistingMerchantInvitationService invitationService
    ) {
        this.invitationService = invitationService;
    }

    @PostMapping
    public ResponseEntity<ExistingMerchantInvitationResponse> invite(
            @PathVariable UUID tenantId,
            @Valid @RequestBody InviteExistingMerchantRequest request
    ) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(invitationService.invite(tenantId, request));
    }
}
