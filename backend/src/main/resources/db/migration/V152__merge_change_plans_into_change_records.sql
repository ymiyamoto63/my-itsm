ALTER TABLE change_records
    ADD COLUMN risk text,
    ADD COLUMN planned_start timestamptz,
    ADD COLUMN planned_end timestamptz,
    ADD CONSTRAINT change_records_risk_is_known CHECK (risk IN ('LOW', 'MEDIUM', 'HIGH')),
    ADD CONSTRAINT change_records_plan_is_whole
        CHECK ((risk IS NULL) = (planned_start IS NULL) AND (planned_start IS NULL) = (planned_end IS NULL)),
    ADD CONSTRAINT change_records_ends_after_it_starts CHECK (planned_end > planned_start);

CREATE INDEX change_records_planned_start ON change_records (planned_start) WHERE planned_start IS NOT NULL;

ALTER TABLE service_requests
    DROP COLUMN change_risk,
    DROP COLUMN planned_start,
    DROP COLUMN planned_end;
