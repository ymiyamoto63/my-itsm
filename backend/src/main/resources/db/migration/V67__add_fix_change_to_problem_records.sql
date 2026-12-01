ALTER TABLE problem_records
    ADD COLUMN fix_change_id uuid REFERENCES service_requests (id) ON DELETE SET NULL;

CREATE INDEX problem_records_fix_change_id_idx ON problem_records (fix_change_id);

CREATE INDEX problem_records_known_error_idx ON problem_records (request_id) WHERE known_error;
