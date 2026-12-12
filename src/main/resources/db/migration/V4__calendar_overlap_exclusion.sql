CREATE EXTENSION IF NOT EXISTS btree_gist;

ALTER TABLE calendar_entry
    ADD CONSTRAINT excl_calendar_entry_no_overlap
    EXCLUDE USING gist (
        facility_id WITH =,
        tstzrange(start_at, end_at, '[)') WITH &&
    )
    WHERE (
        (kind = 'BOOKING' AND status IN ('PENDING', 'CONFIRMED'))
        OR (kind = 'EXTERNAL_BLOCK' AND status = 'ACTIVE')
    );
