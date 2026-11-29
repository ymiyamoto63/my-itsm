CREATE TABLE request_participants (
    request_id uuid        NOT NULL REFERENCES service_requests (id) ON DELETE CASCADE,
    user_id    uuid        NOT NULL REFERENCES users (id),
    added_at   timestamptz NOT NULL DEFAULT now(),
    PRIMARY KEY (request_id, user_id)
);

CREATE INDEX request_participants_user ON request_participants (user_id);
