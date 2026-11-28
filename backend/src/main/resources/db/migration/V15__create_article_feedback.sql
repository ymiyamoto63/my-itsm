CREATE TABLE article_feedback (
    article_id uuid        NOT NULL REFERENCES articles (id) ON DELETE CASCADE,
    user_id    uuid        NOT NULL REFERENCES users (id) ON DELETE CASCADE,
    helpful    boolean     NOT NULL,
    updated_at timestamptz NOT NULL DEFAULT now(),
    PRIMARY KEY (article_id, user_id)
);

CREATE INDEX article_feedback_user ON article_feedback (user_id);
