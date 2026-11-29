package com.Nova.Merch.Notification.Repository;

import com.Nova.Merch.Notification.Entity.EmailOutboxMessage;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface EmailOutboxRepository extends JpaRepository<EmailOutboxMessage, UUID> {

    Optional<EmailOutboxMessage> findByIdempotencyKey(String idempotencyKey);

    @Query(value = """
            SELECT *
            FROM email_outbox
            WHERE (status = 'PENDING' AND available_at <= :now)
               OR (status = 'PROCESSING' AND locked_until <= :now)
            ORDER BY available_at ASC
            LIMIT :batchSize
            FOR UPDATE SKIP LOCKED
            """, nativeQuery = true)
    List<EmailOutboxMessage> claimDueMessages(
            @Param("now") Instant now,
            @Param("batchSize") int batchSize
    );
}
