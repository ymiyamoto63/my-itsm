ALTER TABLE request_types
    ADD COLUMN standard_change boolean NOT NULL DEFAULT false,
    ADD CONSTRAINT request_types_standard_change_is_a_change CHECK (NOT standard_change OR work_category = 'CHANGE');

CREATE TABLE change_records (
    request_id    uuid PRIMARY KEY REFERENCES service_requests (id) ON DELETE CASCADE,
    emergency     boolean NOT NULL,
    rollback_plan text    NOT NULL
);
