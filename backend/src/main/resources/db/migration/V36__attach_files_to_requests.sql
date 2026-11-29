ALTER TABLE attachments
    ADD COLUMN request_id uuid REFERENCES service_requests (id) ON DELETE CASCADE,
    ADD CONSTRAINT attachments_on_a_request_or_a_comment CHECK (request_id IS NULL OR activity_id IS NULL);

CREATE INDEX attachments_request_id_idx ON attachments (request_id);

ALTER TABLE attachments ALTER COLUMN uploaded_at SET DEFAULT clock_timestamp();
