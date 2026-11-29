package com.Nova.Merch.Notification.Repository;

import com.Nova.Merch.Notification.Entity.EmailOutboxMessage;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;
import java.util.UUID;

public interface EmailOutboxRepository extends JpaRepository<EmailOutboxMessage, UUID> {
    Optional<EmailOutboxMessage> findByIdempotencyKey(String idempotencyKey);
}
