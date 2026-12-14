ALTER TABLE communication_message
    ADD COLUMN IF NOT EXISTS attachments JSONB;