package com.Nova.Merch.Notification.Service;

import com.Nova.Merch.Notification.Entity.EmailOutboxMessage;
import com.Nova.Merch.Notification.Repository.EmailOutboxRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.UUID;

@Service
public class EmailOutboxService {

    private final EmailOutboxRepository repository;
    private final OutboxPayloadEncryptionService encryptionService;

    public EmailOutboxService(
            EmailOutboxRepository repository,
            OutboxPayloadEncryptionService encryptionService
    ) {
        this.repository = repository;
        this.encryptionService = encryptionService;
    }

    @Transactional
    public EmailOutboxMessage enqueueMerchantInvitation(
            String recipient,
            String merchantName,
            String rawSetupToken,
            UUID membershipId
    ) {
        String idempotencyKey = "merchant-invitation:" + membershipId;
        return repository.findByIdempotencyKey(idempotencyKey)
                .orElseGet(() -> {
                    String encryptedPayload = encryptionService.encrypt(rawSetupToken);
                    return repository.save(new EmailOutboxMessage(
                            "MERCHANT_INVITATION",
                            recipient,
                            "Complete your NovaMerch merchant account setup",
                            encryptedPayload,
                            idempotencyKey
                    ));
                });
    }
}
