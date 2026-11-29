CREATE TABLE satisfaction_ratings (
    request_id uuid        PRIMARY KEY REFERENCES service_requests (id) ON DELETE CASCADE,
    rater_id   uuid        NOT NULL REFERENCES users (id),
    rating     smallint    NOT NULL,
    comment    text        NOT NULL DEFAULT '',
    rated_at   timestamptz NOT NULL DEFAULT now(),
    CONSTRAINT satisfaction_ratings_rating_is_in_range CHECK (rating BETWEEN 1 AND 5)
);

CREATE INDEX satisfaction_ratings_rater ON satisfaction_ratings (rater_id);
