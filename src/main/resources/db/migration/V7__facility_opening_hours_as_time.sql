CREATE TABLE facility_opening_hours (
    facility_id UUID NOT NULL REFERENCES facility(id) ON DELETE CASCADE,
    day_of_week VARCHAR(9) NOT NULL CHECK (day_of_week IN
        ('MONDAY', 'TUESDAY', 'WEDNESDAY', 'THURSDAY', 'FRIDAY', 'SATURDAY', 'SUNDAY')),
    closed BOOLEAN NOT NULL,
    opens_at TIME,
    closes_at TIME,
    PRIMARY KEY (facility_id, day_of_week),
    -- closes_at = 00:00 means midnight at the end of the day.
    CONSTRAINT chk_facility_opening_hours_interval CHECK (
        (closed AND opens_at IS NULL AND closes_at IS NULL)
        OR (NOT closed AND opens_at IS NOT NULL AND closes_at IS NOT NULL
            AND (opens_at < closes_at OR closes_at = TIME '00:00'))
    )
);

-- Accepts "08:00-22:00" for the whole week, or "MONDAY: 08:00-22:00; SUNDAY: CLOSED".
-- Facilities with any other text are left without opening hours.
DO $$
DECLARE
    item RECORD;
    part TEXT;
    fields TEXT[];
    days CONSTANT TEXT[] := ARRAY['MONDAY', 'TUESDAY', 'WEDNESDAY', 'THURSDAY', 'FRIDAY', 'SATURDAY', 'SUNDAY'];
    hours CONSTANT TEXT := '(\d{1,2}:\d{2})\s*[-–—]\s*(\d{1,2}:\d{2})';
BEGIN
    FOR item IN SELECT id, opening_hours FROM facility WHERE TRIM(opening_hours) <> '' LOOP
        BEGIN
            fields := regexp_match(item.opening_hours, '^\s*' || hours || '\s*$');
            IF fields IS NOT NULL THEN
                INSERT INTO facility_opening_hours (facility_id, day_of_week, closed, opens_at, closes_at)
                SELECT item.id, day, FALSE, fields[1]::TIME, REPLACE(fields[2], '24:00', '00:00')::TIME
                FROM UNNEST(days) AS day;
            ELSE
                FOREACH part IN ARRAY regexp_split_to_array(item.opening_hours, ';') LOOP
                    fields := regexp_match(UPPER(part), '^\s*([A-Z]+):\s*(?:(CLOSED)|' || hours || ')\s*$');
                    IF fields IS NULL THEN
                        RAISE data_exception;
                    END IF;
                    INSERT INTO facility_opening_hours (facility_id, day_of_week, closed, opens_at, closes_at)
                    VALUES (item.id, fields[1], fields[2] IS NOT NULL,
                            fields[3]::TIME, REPLACE(fields[4], '24:00', '00:00')::TIME);
                END LOOP;
            END IF;
        EXCEPTION WHEN data_exception OR integrity_constraint_violation THEN
            RAISE WARNING 'Opening hours of facility % could not be converted: %', item.id, item.opening_hours;
        END;
    END LOOP;
END $$;

ALTER TABLE facility DROP COLUMN opening_hours;
