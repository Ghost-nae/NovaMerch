package com.Nova.Merch.Identity.Controller;

import com.Nova.Merch.Identity.DTO.AcceptTenantInvitationRequest;
import com.Nova.Merch.Identity.DTO.TenantInvitationAcceptanceResponse;
import com.Nova.Merch.Identity.Service.ExistingTenantInvitationAcceptanceService;
import com.Nova.Merch.Security.Service.CurrentIdentityService;
import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/v1/tenant-invitations")
public class TenantInvitationController {

    private final ExistingTenantInvitationAcceptanceService acceptanceService;
    private final CurrentIdentityService currentIdentityService;

    public TenantInvitationController(
            ExistingTenantInvitationAcceptanceService acceptanceService,
            CurrentIdentityService currentIdentityService
    ) {
        this.acceptanceService = acceptanceService;
        this.currentIdentityService = currentIdentityService;
    }

    @PostMapping("/accept")
    public ResponseEntity<TenantInvitationAcceptanceResponse> accept(
            @Valid @RequestBody AcceptTenantInvitationRequest request
    ) {
        var membershipId = acceptanceService.acceptInvitation(
                request.token(),
                currentIdentityService.requireActiveIdentity().getId()
        );
        return ResponseEntity.ok(new TenantInvitationAcceptanceResponse(
                "Tenant invitation accepted successfully",
                membershipId
        ));
    }
}
