ALTER TABLE communication_message
    ADD COLUMN IF NOT EXISTS scheduled_send_time TIMESTAMPTZ;

ALTER TABLE outbox_events
    ADD COLUMN IF NOT EXISTS available_at TIMESTAMPTZ NOT NULL DEFAULT NOW();

CREATE INDEX IF NOT EXISTS idx_outbox_pending_available
    ON outbox_events (status, available_at);