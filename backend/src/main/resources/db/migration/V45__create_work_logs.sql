CREATE TABLE work_logs (
    id         uuid        PRIMARY KEY DEFAULT uuidv7(),
    request_id uuid        NOT NULL REFERENCES service_requests (id) ON DELETE CASCADE,
    author_id  uuid        NOT NULL REFERENCES users (id),
    minutes    integer     NOT NULL CONSTRAINT work_logs_minutes_fit_a_day CHECK (minutes BETWEEN 1 AND 1440),
    worked_on  date        NOT NULL,
    note       text        NOT NULL,
    created_at timestamptz NOT NULL DEFAULT now()
);

CREATE INDEX work_logs_request_id_idx ON work_logs (request_id);
CREATE INDEX work_logs_author_id_idx ON work_logs (author_id);
CREATE INDEX work_logs_worked_on_idx ON work_logs (worked_on);
