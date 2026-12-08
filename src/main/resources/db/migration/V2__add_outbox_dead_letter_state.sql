ALTER TABLE claim_event_outbox
    ADD COLUMN dead_lettered_at timestamp with time zone;

CREATE INDEX idx_claim_event_outbox_ready
    ON claim_event_outbox (published_at, dead_lettered_at, created_at);
