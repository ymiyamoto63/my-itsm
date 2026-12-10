ALTER TABLE service_plans
    ADD COLUMN availability_target numeric(6, 3),
    ADD CONSTRAINT service_plans_availability_target_fits CHECK (availability_target > 0 AND availability_target <= 100);
