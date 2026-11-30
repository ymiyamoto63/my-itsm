ALTER TABLE request_activity
    ADD COLUMN edited_at timestamptz,
    ADD COLUMN deleted   boolean NOT NULL DEFAULT false,
    ADD CONSTRAINT request_activity_only_comments_change CHECK (kind = 'COMMENTED' OR (edited_at IS NULL AND NOT deleted)),
    ADD CONSTRAINT request_activity_deleted_comments_are_empty CHECK (NOT deleted OR body = '');
