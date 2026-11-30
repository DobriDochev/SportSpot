CREATE EXTENSION IF NOT EXISTS pgcrypto;
CREATE EXTENSION IF NOT EXISTS btree_gist;

CREATE TABLE IF NOT EXISTS app_user (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    email VARCHAR(255) NOT NULL UNIQUE,
    password_hash VARCHAR(255) NOT NULL,
    display_name VARCHAR(150) NOT NULL,
    role VARCHAR(20) NOT NULL CHECK (role IN ('PLAYER', 'OWNER', 'ADMIN')),
    active BOOLEAN NOT NULL DEFAULT TRUE,
    created_at TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

CREATE TABLE IF NOT EXISTS sport (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    code VARCHAR(50) NOT NULL UNIQUE,
    name VARCHAR(120) NOT NULL,
    weight_temp NUMERIC(4, 3) NOT NULL,
    weight_wind NUMERIC(4, 3) NOT NULL,
    weight_precipitation NUMERIC(4, 3) NOT NULL,
    threshold_config JSONB,
    CONSTRAINT chk_sport_weights_sum CHECK (
        ABS((weight_temp + weight_wind + weight_precipitation) - 1.000) < 0.001
        AND weight_temp >= 0
        AND weight_wind >= 0
        AND weight_precipitation >= 0
    )
);

CREATE TABLE IF NOT EXISTS facility (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    name VARCHAR(200) NOT NULL,
    address VARCHAR(300),
    latitude DOUBLE PRECISION NOT NULL CHECK (latitude BETWEEN -90 AND 90),
    longitude DOUBLE PRECISION NOT NULL CHECK (longitude BETWEEN -180 AND 180),
    indoor BOOLEAN NOT NULL,
    management_type VARCHAR(20) NOT NULL CHECK (management_type IN ('MANAGED', 'PUBLIC')),
    owner_id UUID REFERENCES app_user(id),
    surface VARCHAR(100),
    opening_hours VARCHAR(200),
    maintenance_status VARCHAR(50) NOT NULL DEFAULT 'ACTIVE',
    active BOOLEAN NOT NULL DEFAULT TRUE,
    CONSTRAINT chk_facility_owner_managed CHECK (
        (management_type = 'MANAGED' AND owner_id IS NOT NULL)
        OR (management_type = 'PUBLIC')
    )
);

CREATE TABLE IF NOT EXISTS facility_sport (
    facility_id UUID NOT NULL REFERENCES facility(id) ON DELETE CASCADE,
    sport_id UUID NOT NULL REFERENCES sport(id) ON DELETE CASCADE,
    PRIMARY KEY (facility_id, sport_id)
);

CREATE TABLE IF NOT EXISTS calendar_entry (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    facility_id UUID NOT NULL REFERENCES facility(id),
    created_by UUID REFERENCES app_user(id),
    kind VARCHAR(20) NOT NULL CHECK (kind IN ('BOOKING', 'EXTERNAL_BLOCK')),
    start_at TIMESTAMPTZ NOT NULL,
    end_at TIMESTAMPTZ NOT NULL,
    status VARCHAR(20) NOT NULL CHECK (status IN ('PENDING', 'CONFIRMED', 'REJECTED', 'EXPIRED', 'ACTIVE')),
    expires_at TIMESTAMPTZ,
    external_reference VARCHAR(255),
    created_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    CONSTRAINT chk_calendar_time_order CHECK (end_at > start_at)
);

CREATE TABLE IF NOT EXISTS community_event (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    facility_id UUID NOT NULL REFERENCES facility(id),
    organizer_id UUID NOT NULL REFERENCES app_user(id),
    sport_id UUID NOT NULL REFERENCES sport(id),
    start_at TIMESTAMPTZ NOT NULL,
    end_at TIMESTAMPTZ NOT NULL,
    status VARCHAR(20) NOT NULL,
    invite_token_hash VARCHAR(255) NOT NULL UNIQUE,
    created_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    CONSTRAINT chk_event_time_order CHECK (end_at > start_at)
);

CREATE TABLE IF NOT EXISTS data_report (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    facility_id UUID NOT NULL REFERENCES facility(id),
    reporter_id UUID NOT NULL REFERENCES app_user(id),
    category VARCHAR(100) NOT NULL,
    description TEXT NOT NULL,
    status VARCHAR(20) NOT NULL DEFAULT 'OPEN' CHECK (status IN ('OPEN', 'APPROVED', 'REJECTED')),
    reviewed_by UUID REFERENCES app_user(id),
    reviewed_at TIMESTAMPTZ,
    created_at TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

DO $$
BEGIN
    IF NOT EXISTS (
        SELECT 1
        FROM pg_constraint
        WHERE conname = 'excl_calendar_no_overlap'
    ) THEN
        ALTER TABLE calendar_entry
            ADD CONSTRAINT excl_calendar_no_overlap
            EXCLUDE USING gist (
                facility_id WITH =,
                tstzrange(start_at, end_at, '[)') WITH &&
            )
            WHERE (
                (kind = 'BOOKING' AND status IN ('PENDING', 'CONFIRMED'))
                OR (kind = 'EXTERNAL_BLOCK' AND status = 'ACTIVE')
            );
    END IF;
END
$$;

CREATE INDEX IF NOT EXISTS idx_facility_sport_sport_id ON facility_sport (sport_id);
CREATE INDEX IF NOT EXISTS idx_facility_active_mgmt ON facility (active, management_type);
CREATE INDEX IF NOT EXISTS idx_calendar_facility_window ON calendar_entry (facility_id, start_at, end_at, status);
CREATE INDEX IF NOT EXISTS idx_data_report_status_created ON data_report (status, created_at);