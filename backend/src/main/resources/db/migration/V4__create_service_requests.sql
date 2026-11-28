ALTER TABLE service_projects ADD COLUMN request_counter integer NOT NULL DEFAULT 0;

CREATE TABLE service_requests (
    id                uuid        PRIMARY KEY DEFAULT uuidv7(),
    project_id        uuid        NOT NULL REFERENCES service_projects (id),
    number            integer     NOT NULL,
    request_type_id   uuid        REFERENCES request_types (id) ON DELETE SET NULL,
    request_type_name text        NOT NULL,
    summary           text        NOT NULL,
    details           text        NOT NULL DEFAULT '',
    answers           jsonb       NOT NULL DEFAULT '[]',
    status            text        NOT NULL,
    reporter_id       uuid        NOT NULL REFERENCES users (id),
    created_at        timestamptz NOT NULL DEFAULT now(),
    CONSTRAINT service_requests_number_is_positive CHECK (number > 0),
    CONSTRAINT service_requests_answers_is_array CHECK (jsonb_typeof(answers) = 'array'),
    CONSTRAINT service_requests_status_is_known
        CHECK (status IN ('WAITING_FOR_SUPPORT', 'IN_PROGRESS', 'WAITING_FOR_CUSTOMER', 'RESOLVED', 'CLOSED'))
);

CREATE UNIQUE INDEX service_requests_project_number_key ON service_requests (project_id, number);
CREATE INDEX service_requests_reporter ON service_requests (reporter_id, created_at DESC);
