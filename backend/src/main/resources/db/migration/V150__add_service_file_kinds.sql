ALTER TABLE service_files
    ADD COLUMN kind text NOT NULL DEFAULT 'OTHER',
    ADD CONSTRAINT service_files_kind_is_known CHECK (kind IN ('DAILY_REPORT', 'MONTHLY_REPORT', 'MANUAL', 'OTHER'));
