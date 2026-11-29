package com.Nova.Merch.Notification.Service;

import com.Nova.Merch.Notification.Entity.EmailOutboxMessage;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.util.List;

@Component
@ConditionalOnProperty(
        prefix = "notifications.email",
        name = "enabled",
        havingValue = "true"
)
public class EmailOutboxWorker {

    private static final Logger log = LoggerFactory.getLogger(EmailOutboxWorker.class);

    private final EmailOutboxDispatchService dispatchService;
    private final MerchantInvitationEmailSender emailSender;
    private final int batchSize;

    public EmailOutboxWorker(
            EmailOutboxDispatchService dispatchService,
            MerchantInvitationEmailSender emailSender,
            @Value("${notifications.outbox.batch-size:10}") int batchSize
    ) {
        this.dispatchService = dispatchService;
        this.emailSender = emailSender;
        this.batchSize = batchSize;
    }

    @Scheduled(fixedDelayString = "${notifications.outbox.poll-interval:5000}")
    public void dispatchPendingEmails() {
        List<EmailOutboxMessage> messages = dispatchService.claimDueMessages(batchSize);

        for (EmailOutboxMessage message : messages) {
            try {
                if (!"MERCHANT_INVITATION".equals(message.getEventType())) {
                    throw new IllegalStateException("Unsupported outbox event type");
                }

                emailSender.sendInvitation(
                        message.getRecipient(),
                        message.getSubject(),
                        message.getEncryptedPayload()
                );
                dispatchService.markSent(message.getId());
            } catch (RuntimeException exception) {
                String safeError = "Delivery failed (" + exception.getClass().getSimpleName() + ")";
                dispatchService.recordDeliveryFailure(message.getId(), safeError);
                log.warn("Outbox email delivery failed for message {}", message.getId());
            }
        }
    }
}
