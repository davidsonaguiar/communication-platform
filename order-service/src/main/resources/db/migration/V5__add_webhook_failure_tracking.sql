ALTER TABLE event_subscription
    ADD COLUMN consecutive_failures INTEGER NOT NULL DEFAULT 0,
    ADD COLUMN last_failure_at TIMESTAMPTZ,
    ADD COLUMN disabled_reason VARCHAR(255);