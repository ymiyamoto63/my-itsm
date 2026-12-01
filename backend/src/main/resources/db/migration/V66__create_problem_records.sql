CREATE TABLE problem_records (
    request_id  uuid    PRIMARY KEY REFERENCES service_requests (id) ON DELETE CASCADE,
    root_cause  text    NOT NULL,
    workaround  text    NOT NULL,
    known_error boolean NOT NULL,
    CONSTRAINT problem_records_known_error_has_workaround CHECK (NOT known_error OR workaround <> '')
);
