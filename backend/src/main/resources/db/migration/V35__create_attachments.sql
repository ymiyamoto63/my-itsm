CREATE TABLE attachments (
    id           uuid        PRIMARY KEY,
    uploader_id  uuid        NOT NULL REFERENCES users (id),
    activity_id  uuid        REFERENCES request_activity (id) ON DELETE CASCADE,
    file_name    text        NOT NULL,
    content_type text        NOT NULL,
    size_bytes   integer     NOT NULL,
    content      bytea       NOT NULL,
    uploaded_at  timestamptz NOT NULL DEFAULT now(),
    CONSTRAINT attachments_size_matches_content CHECK (size_bytes > 0 AND size_bytes = octet_length(content))
);

CREATE INDEX attachments_uploader_id_idx ON attachments (uploader_id);
CREATE INDEX attachments_activity_id_idx ON attachments (activity_id);
