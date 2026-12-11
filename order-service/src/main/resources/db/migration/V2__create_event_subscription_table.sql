CREATE TABLE event_subscription (
    id         UUID PRIMARY KEY,
    callback   VARCHAR(512) NOT NULL,
    query      VARCHAR(255),
    active     BOOLEAN      NOT NULL DEFAULT TRUE,
    created_at TIMESTAMPTZ  NOT NULL DEFAULT NOW()
);