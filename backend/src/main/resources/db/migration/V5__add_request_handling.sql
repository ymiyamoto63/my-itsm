ALTER TABLE service_requests
    ADD COLUMN priority    text        NOT NULL DEFAULT 'MEDIUM',
    ADD COLUMN assignee_id uuid        REFERENCES users (id),
    ADD COLUMN updated_at  timestamptz NOT NULL DEFAULT now(),
    ADD CONSTRAINT service_requests_priority_is_known
        CHECK (priority IN ('HIGHEST', 'HIGH', 'MEDIUM', 'LOW', 'LOWEST'));

UPDATE service_requests SET updated_at = created_at;

CREATE INDEX service_requests_queue ON service_requests (status, updated_at DESC);
CREATE INDEX service_requests_assignee ON service_requests (assignee_id, updated_at DESC);

CREATE TABLE request_activity (
    id          uuid        PRIMARY KEY DEFAULT uuidv7(),
    request_id  uuid        NOT NULL REFERENCES service_requests (id) ON DELETE CASCADE,
    actor_id    uuid        NOT NULL REFERENCES users (id),
    kind        text        NOT NULL,
    from_value  text,
    to_value    text,
    body        text,
    internal    boolean     NOT NULL DEFAULT false,
    created_at  timestamptz NOT NULL DEFAULT now(),
    CONSTRAINT request_activity_kind_is_known
        CHECK (kind IN ('STATUS_CHANGED', 'ASSIGNEE_CHANGED', 'PRIORITY_CHANGED', 'COMMENTED')),
    CONSTRAINT request_activity_comment_has_body CHECK ((kind = 'COMMENTED') = (body IS NOT NULL)),
    CONSTRAINT request_activity_only_comments_are_internal CHECK (kind = 'COMMENTED' OR NOT internal)
);

CREATE INDEX request_activity_request ON request_activity (request_id, created_at, id);
