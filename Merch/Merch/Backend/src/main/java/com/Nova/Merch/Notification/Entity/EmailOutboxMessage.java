package com.Nova.Merch.Notification.Entity;

import com.Nova.Merch.Common.Model.BaseEntity;
import com.Nova.Merch.Notification.Model.EmailOutboxStatus;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Index;
import jakarta.persistence.Table;

import java.time.Instant;

@Entity
@Table(
        name = "email_outbox",
        indexes = {
                @Index(name = "idx_email_outbox_dispatch", columnList = "status, available_at"),
                @Index(name = "idx_email_outbox_lease", columnList = "locked_until")
        }
)
public class EmailOutboxMessage extends BaseEntity {

    @Column(name = "event_type", nullable = false, length = 80)
    private String eventType;

    @Column(name = "recipient", nullable = false, length = 255)
    private String recipient;

    @Column(name = "subject", nullable = false, length = 255)
    private String subject;

    @Column(name = "encrypted_payload", nullable = false, columnDefinition = "TEXT")
    private String encryptedPayload;

    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false, length = 20)
    private EmailOutboxStatus status;

    @Column(name = "attempts", nullable = false)
    private int attempts;

    @Column(name = "available_at", nullable = false)
    private Instant availableAt;

    @Column(name = "locked_until")
    private Instant lockedUntil;

    @Column(name = "sent_at")
    private Instant sentAt;

    @Column(name = "last_error", length = 500)
    private String lastError;

    @Column(name = "idempotency_key", nullable = false, unique = true, length = 150)
    private String idempotencyKey;

    protected EmailOutboxMessage() {
    }

    public EmailOutboxMessage(
            String eventType,
            String recipient,
            String subject,
            String encryptedPayload,
            String idempotencyKey
    ) {
        this.eventType = eventType;
        this.recipient = recipient;
        this.subject = subject;
        this.encryptedPayload = encryptedPayload;
        this.idempotencyKey = idempotencyKey;
        this.status = EmailOutboxStatus.PENDING;
        this.attempts = 0;
        this.availableAt = Instant.now();
    }

    public String getEventType() { return eventType; }
    public String getRecipient() { return recipient; }
    public String getSubject() { return subject; }
    public String getEncryptedPayload() { return encryptedPayload; }
    public EmailOutboxStatus getStatus() { return status; }
    public int getAttempts() { return attempts; }
    public Instant getAvailableAt() { return availableAt; }
    public Instant getLockedUntil() { return lockedUntil; }
    public Instant getSentAt() { return sentAt; }
    public String getLastError() { return lastError; }
    public String getIdempotencyKey() { return idempotencyKey; }

    public void markProcessing(Instant leaseExpiry) {
        this.status = EmailOutboxStatus.PROCESSING;
        this.lockedUntil = leaseExpiry;
        this.attempts++;
    }

    public void markSent() {
        this.status = EmailOutboxStatus.SENT;
        this.sentAt = Instant.now();
        this.lockedUntil = null;
        this.lastError = null;
    }

    public void scheduleRetry(Instant nextAttempt, String safeError) {
        this.status = EmailOutboxStatus.PENDING;
        this.availableAt = nextAttempt;
        this.lockedUntil = null;
        this.lastError = safeError;
    }

    public void markFailed(String safeError) {
        this.status = EmailOutboxStatus.FAILED;
        this.lockedUntil = null;
        this.lastError = safeError;
    }
}
