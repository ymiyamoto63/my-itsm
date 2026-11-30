CREATE TABLE major_incidents (
    request_id  uuid PRIMARY KEY REFERENCES service_requests (id) ON DELETE CASCADE,
    declared_by uuid        NOT NULL REFERENCES users (id),
    declared_at timestamptz NOT NULL,
    cause       text,
    actions     text,
    reviewed_by uuid REFERENCES users (id),
    reviewed_at timestamptz,
    CONSTRAINT major_incidents_review_is_whole CHECK (
        (cause IS NULL AND actions IS NULL AND reviewed_at IS NULL AND reviewed_by IS NULL)
        OR (cause IS NOT NULL AND actions IS NOT NULL AND reviewed_at IS NOT NULL AND reviewed_by IS NOT NULL))
);

CREATE INDEX major_incidents_declared_by_idx ON major_incidents (declared_by);
CREATE INDEX major_incidents_reviewed_by_idx ON major_incidents (reviewed_by);
