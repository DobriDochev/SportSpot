CREATE EXTENSION IF NOT EXISTS btree_gist;

DO $$
BEGIN
    IF NOT EXISTS (
        SELECT 1
        FROM pg_constraint
        WHERE conname = 'excl_calendar_no_overlap'
          AND conrelid = 'calendar_entry'::regclass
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