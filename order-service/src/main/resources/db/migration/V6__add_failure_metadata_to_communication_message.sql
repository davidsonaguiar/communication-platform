ALTER TABLE communication_message
    ADD COLUMN failure_reason TEXT,
    ADD COLUMN failed_at TIMESTAMPTZ,
    ADD COLUMN retry_count INTEGER NOT NULL DEFAULT 0;