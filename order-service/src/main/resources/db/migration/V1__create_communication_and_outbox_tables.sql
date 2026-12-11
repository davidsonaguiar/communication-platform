CREATE TABLE communication_message (
                                       id                  UUID PRIMARY KEY,
                                       href                VARCHAR(255) NOT NULL,
                                       idempotency_key     VARCHAR(128),
                                       state               VARCHAR(32)  NOT NULL,
                                       description         TEXT,
                                       message_type        VARCHAR(20)  NOT NULL,
                                       priority            VARCHAR(20),
                                       subject             VARCHAR(255),
                                       content             TEXT         NOT NULL,
                                       scheduled_send_time TIMESTAMPTZ,
                                       send_time           TIMESTAMPTZ,
                                       sender_json         JSONB,
                                       receivers_json      JSONB        NOT NULL,
                                       characteristics_json JSONB,
                                       at_type             VARCHAR(100),
                                       created_at          TIMESTAMPTZ  NOT NULL DEFAULT NOW(),
                                       updated_at          TIMESTAMPTZ  NOT NULL DEFAULT NOW()
);

CREATE UNIQUE INDEX ux_communication_message_idempotency
    ON communication_message (idempotency_key)
    WHERE idempotency_key IS NOT NULL;

CREATE TABLE outbox_events (
                               id             UUID PRIMARY KEY,
                               aggregate_type VARCHAR(100) NOT NULL,
                               aggregate_id   UUID         NOT NULL,
                               event_type     VARCHAR(100) NOT NULL,
                               payload        JSONB        NOT NULL,
                               status         VARCHAR(20)  NOT NULL,
                               retry_count    INT          NOT NULL DEFAULT 0,
                               created_at     TIMESTAMPTZ  NOT NULL DEFAULT NOW(),
                               published_at   TIMESTAMPTZ
);

CREATE INDEX idx_outbox_events_status_created
    ON outbox_events (status, created_at)
    WHERE status = 'PENDING';