ALTER TABLE retention_policies
    ADD COLUMN ended_company_days integer NOT NULL DEFAULT 90,
    ADD CONSTRAINT retention_policies_ended_company_days_in_range CHECK (ended_company_days BETWEEN 0 AND 3650);
