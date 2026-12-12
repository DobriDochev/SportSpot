CREATE TABLE community_event (
    id UUID PRIMARY KEY,
    facility_id UUID NOT NULL REFERENCES facility (id),
    sport_id UUID NOT NULL REFERENCES sport (id),
    organizer_id UUID NOT NULL REFERENCES app_user (id),
    title VARCHAR(160),
    start_at TIMESTAMPTZ NOT NULL,
    end_at TIMESTAMPTZ NOT NULL,
    invite_token_hash VARCHAR(64) NOT NULL UNIQUE,
    status VARCHAR(30) NOT NULL,
    active BOOLEAN NOT NULL DEFAULT TRUE,
    expires_at TIMESTAMPTZ,
    created_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    CONSTRAINT chk_community_event_time_range CHECK (end_at > start_at),
    CONSTRAINT chk_community_event_status CHECK (status IN ('ACTIVE', 'EXPIRED', 'CANCELLED'))
);

CREATE INDEX idx_community_event_facility_window
    ON community_event (facility_id, start_at, end_at);

CREATE INDEX idx_community_event_active_end_at
    ON community_event (active, end_at);
