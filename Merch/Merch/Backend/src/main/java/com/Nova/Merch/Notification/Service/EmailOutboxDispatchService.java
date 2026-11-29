package com.Nova.Merch.Notification.Service;

import com.Nova.Merch.Notification.Entity.EmailOutboxMessage;
import com.Nova.Merch.Notification.Repository.EmailOutboxRepository;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

@Service
public class EmailOutboxDispatchService {

    private final EmailOutboxRepository repository;
    private final Duration leaseDuration;
    private final int maxAttempts;

    public EmailOutboxDispatchService(
            EmailOutboxRepository repository,
            @Value("${notifications.outbox.lease-duration:PT2M}") Duration leaseDuration,
            @Value("${notifications.outbox.max-attempts:8}") int maxAttempts
    ) {
        this.repository = repository;
        this.leaseDuration = leaseDuration;
        this.maxAttempts = maxAttempts;
    }

    @Transactional
    public List<EmailOutboxMessage> claimDueMessages(int batchSize) {
        Instant now = Instant.now();
        List<EmailOutboxMessage> messages = repository.claimDueMessages(now, batchSize);
        messages.forEach(message -> message.markProcessing(now.plus(leaseDuration)));
        return messages;
    }

    @Transactional
    public void markSent(UUID messageId) {
        repository.findById(messageId).ifPresent(message -> {
            message.markSent();
            repository.save(message);
        });
    }

    @Transactional
    public void recordDeliveryFailure(UUID messageId, String safeError) {
        repository.findById(messageId).ifPresent(message -> {
            if (message.getAttempts() >= maxAttempts) {
                message.markFailed(safeError);
            } else {
                long delaySeconds = Math.min(
                        3600L,
                        30L << Math.min(Math.max(message.getAttempts() - 1, 0), 7)
                );
                message.scheduleRetry(Instant.now().plusSeconds(delaySeconds), safeError);
            }
            repository.save(message);
        });
    }
}
