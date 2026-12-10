ALTER TABLE services ADD COLUMN replies_need_approval boolean NOT NULL DEFAULT false;

ALTER TABLE request_activity
    ADD COLUMN reply_review   text,
    ADD COLUMN reviewer_id    uuid REFERENCES users (id),
    ADD COLUMN decline_reason text,
    ADD CONSTRAINT request_activity_reply_review_is_known
        CHECK (reply_review IN ('PENDING', 'APPROVED', 'DECLINED')),
    ADD CONSTRAINT request_activity_only_replies_are_reviewed
        CHECK (reply_review IS NULL OR (kind = 'COMMENTED' AND NOT internal)),
    ADD CONSTRAINT request_activity_decided_reviews_have_a_reviewer
        CHECK ((reviewer_id IS NOT NULL) = COALESCE(reply_review IN ('APPROVED', 'DECLINED'), false)),
    ADD CONSTRAINT request_activity_declined_reviews_have_a_reason
        CHECK ((decline_reason IS NOT NULL) = COALESCE(reply_review = 'DECLINED', false));

CREATE INDEX request_activity_reviewer_id_idx ON request_activity (reviewer_id);
CREATE INDEX request_activity_pending_replies_idx ON request_activity (request_id) WHERE reply_review = 'PENDING';
