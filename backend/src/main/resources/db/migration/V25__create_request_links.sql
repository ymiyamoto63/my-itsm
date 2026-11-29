CREATE TABLE request_links (
    id         uuid        PRIMARY KEY DEFAULT uuidv7(),
    from_id    uuid        NOT NULL REFERENCES service_requests (id) ON DELETE CASCADE,
    to_id      uuid        NOT NULL REFERENCES service_requests (id) ON DELETE CASCADE,
    kind       text        NOT NULL,
    created_at timestamptz NOT NULL DEFAULT now(),
    CONSTRAINT request_links_kind_is_known CHECK (kind IN ('RELATES', 'DUPLICATES', 'BLOCKS')),
    CONSTRAINT request_links_not_to_itself CHECK (from_id <> to_id),
    CONSTRAINT request_links_once UNIQUE (from_id, to_id)
);

CREATE INDEX request_links_to ON request_links (to_id);
