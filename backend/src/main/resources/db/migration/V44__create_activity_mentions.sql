CREATE TABLE activity_mentions (
    activity_id uuid NOT NULL REFERENCES request_activity (id) ON DELETE CASCADE,
    user_id     uuid NOT NULL REFERENCES users (id),
    PRIMARY KEY (activity_id, user_id)
);

CREATE INDEX activity_mentions_user_id_idx ON activity_mentions (user_id);
