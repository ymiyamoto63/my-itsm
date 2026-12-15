CREATE UNIQUE INDEX request_activity_id_kind_key ON request_activity (id, kind);

CREATE TABLE request_comments (
    activity_id uuid NOT NULL,
    kind text DEFAULT 'COMMENTED'::text NOT NULL,
    body text NOT NULL,
    internal boolean DEFAULT false NOT NULL,
    edited_at timestamp with time zone,
    deleted boolean DEFAULT false NOT NULL,
    reply_review text,
    reviewer_id uuid,
    decline_reason text,
    CONSTRAINT request_comments_pkey PRIMARY KEY (activity_id),
    CONSTRAINT request_comments_activity_fkey FOREIGN KEY (activity_id, kind) REFERENCES request_activity(id, kind) ON DELETE CASCADE,
    CONSTRAINT request_comments_reviewer_id_fkey FOREIGN KEY (reviewer_id) REFERENCES users(id),
    CONSTRAINT request_comments_belong_to_comments CHECK ((kind = 'COMMENTED'::text)),
    CONSTRAINT request_comments_decided_reviews_have_a_reviewer CHECK (((reviewer_id IS NOT NULL) = COALESCE((reply_review = ANY (ARRAY['APPROVED'::text, 'DECLINED'::text])), false))),
    CONSTRAINT request_comments_declined_reviews_have_a_reason CHECK (((decline_reason IS NOT NULL) = COALESCE((reply_review = 'DECLINED'::text), false))),
    CONSTRAINT request_comments_deleted_are_empty CHECK (((NOT deleted) OR (body = ''::text))),
    CONSTRAINT request_comments_only_replies_are_reviewed CHECK (((reply_review IS NULL) OR (NOT internal))),
    CONSTRAINT request_comments_reply_review_is_known CHECK ((reply_review = ANY (ARRAY['PENDING'::text, 'APPROVED'::text, 'DECLINED'::text])))
);
CREATE INDEX request_comments_activity_kind ON request_comments (activity_id, kind);
CREATE INDEX request_comments_pending_replies_idx ON request_comments (activity_id) WHERE (reply_review = 'PENDING'::text);
CREATE INDEX request_comments_reviewer_id_idx ON request_comments (reviewer_id);

INSERT INTO request_comments (activity_id, kind, body, internal, edited_at, deleted, reply_review, reviewer_id, decline_reason)
SELECT id, kind, body, internal, edited_at, deleted, reply_review, reviewer_id, decline_reason
FROM request_activity
WHERE kind = 'COMMENTED';

ALTER TABLE activity_mentions DROP CONSTRAINT activity_mentions_activity_id_fkey;
ALTER TABLE activity_mentions ADD CONSTRAINT activity_mentions_activity_id_fkey FOREIGN KEY (activity_id) REFERENCES request_comments(activity_id) ON DELETE CASCADE;
ALTER TABLE attachments DROP CONSTRAINT attachments_activity_id_fkey;
ALTER TABLE attachments ADD CONSTRAINT attachments_activity_id_fkey FOREIGN KEY (activity_id) REFERENCES request_comments(activity_id) ON DELETE CASCADE;

ALTER TABLE request_activity
    DROP CONSTRAINT request_activity_comment_has_body,
    DROP CONSTRAINT request_activity_decided_reviews_have_a_reviewer,
    DROP CONSTRAINT request_activity_declined_reviews_have_a_reason,
    DROP CONSTRAINT request_activity_deleted_comments_are_empty,
    DROP CONSTRAINT request_activity_only_comments_are_internal,
    DROP CONSTRAINT request_activity_only_comments_change,
    DROP CONSTRAINT request_activity_only_replies_are_reviewed,
    DROP CONSTRAINT request_activity_reply_review_is_known,
    DROP CONSTRAINT request_activity_reviewer_id_fkey;
DROP INDEX request_activity_pending_replies_idx;
DROP INDEX request_activity_reviewer_id_idx;
ALTER TABLE request_activity
    DROP COLUMN body,
    DROP COLUMN internal,
    DROP COLUMN edited_at,
    DROP COLUMN deleted,
    DROP COLUMN reply_review,
    DROP COLUMN reviewer_id,
    DROP COLUMN decline_reason;
