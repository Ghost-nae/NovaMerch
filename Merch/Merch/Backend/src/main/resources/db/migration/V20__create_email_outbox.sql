CREATE TABLE email_outbox (
    id UUID PRIMARY KEY,
    event_type VARCHAR(80) NOT NULL,
    recipient VARCHAR(255) NOT NULL,
    subject VARCHAR(255) NOT NULL,
    encrypted_payload TEXT NOT NULL,
    status VARCHAR(20) NOT NULL DEFAULT 'PENDING',
    attempts INTEGER NOT NULL DEFAULT 0,
    available_at TIMESTAMPTZ NOT NULL,
    locked_until TIMESTAMPTZ,
    sent_at TIMESTAMPTZ,
    last_error VARCHAR(500),
    idempotency_key VARCHAR(150) NOT NULL,
    created_at TIMESTAMPTZ NOT NULL,
    updated_at TIMESTAMPTZ NOT NULL,

    CONSTRAINT uq_email_outbox_idempotency_key UNIQUE (idempotency_key),
    CONSTRAINT chk_email_outbox_status
        CHECK (status IN ('PENDING', 'PROCESSING', 'SENT', 'FAILED')),
    CONSTRAINT chk_email_outbox_attempts
        CHECK (attempts >= 0)
);

CREATE INDEX idx_email_outbox_dispatch
    ON email_outbox(status, available_at);

CREATE INDEX idx_email_outbox_lease
    ON email_outbox(locked_until);
