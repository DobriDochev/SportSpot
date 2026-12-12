ALTER TABLE community_event
    ADD COLUMN IF NOT EXISTS title VARCHAR(160),
    ADD COLUMN IF NOT EXISTS active BOOLEAN NOT NULL DEFAULT TRUE,
    ADD COLUMN IF NOT EXISTS expires_at TIMESTAMPTZ;

ALTER TABLE community_event
    ALTER COLUMN invite_token_hash TYPE VARCHAR(64),
    ALTER COLUMN status TYPE VARCHAR(30);

DO $$
BEGIN
    IF NOT EXISTS (
        SELECT 1
        FROM pg_constraint
        WHERE conname = 'chk_community_event_status'
    ) THEN
        ALTER TABLE community_event
            ADD CONSTRAINT chk_community_event_status
            CHECK (status IN ('ACTIVE', 'EXPIRED', 'CANCELLED'));
    END IF;
END
$$;

CREATE INDEX IF NOT EXISTS idx_community_event_facility_window
    ON community_event (facility_id, start_at, end_at);

CREATE INDEX IF NOT EXISTS idx_community_event_active_end_at
    ON community_event (active, end_at);
