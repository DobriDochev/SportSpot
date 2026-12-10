ALTER TABLE data_report
    ADD COLUMN IF NOT EXISTS target_field VARCHAR(50),
    ADD COLUMN IF NOT EXISTS proposed_value VARCHAR(200),
    ADD COLUMN IF NOT EXISTS rejection_reason TEXT,
    ADD COLUMN IF NOT EXISTS created_at TIMESTAMPTZ NOT NULL DEFAULT NOW();

ALTER TABLE data_report
    DROP CONSTRAINT IF EXISTS chk_data_report_target_field;

ALTER TABLE data_report
    ADD CONSTRAINT chk_data_report_target_field
        CHECK (target_field IS NULL OR target_field IN ('MAINTENANCE_STATUS', 'OPENING_HOURS'));

ALTER TABLE data_report
    DROP CONSTRAINT IF EXISTS chk_data_report_rejection_reason;

ALTER TABLE data_report
    ADD CONSTRAINT chk_data_report_rejection_reason
        CHECK (
            status <> 'REJECTED'
            OR (rejection_reason IS NOT NULL AND LENGTH(TRIM(rejection_reason)) > 0)
        );

CREATE INDEX IF NOT EXISTS idx_data_report_status_created_at
    ON data_report (status, created_at DESC);