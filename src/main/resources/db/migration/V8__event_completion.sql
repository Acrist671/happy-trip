ALTER TABLE events ADD COLUMN completed_at timestamptz;

ALTER TABLE events
    ADD CONSTRAINT chk_event_completion
        CHECK (completed_at IS NULL OR (completed_at >= starts_at AND cancelled_at IS NULL));
