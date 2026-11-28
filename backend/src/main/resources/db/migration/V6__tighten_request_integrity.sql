ALTER TABLE request_activity
    ADD COLUMN from_user_id uuid REFERENCES users (id),
    ADD COLUMN to_user_id   uuid REFERENCES users (id);

UPDATE request_activity
SET from_user_id = from_value::uuid,
    to_user_id   = to_value::uuid,
    from_value   = NULL,
    to_value     = NULL
WHERE kind = 'ASSIGNEE_CHANGED';

ALTER TABLE request_activity
    ADD CONSTRAINT request_activity_values_fit_the_kind CHECK (
        CASE kind
            WHEN 'ASSIGNEE_CHANGED' THEN from_value IS NULL AND to_value IS NULL
                AND from_user_id IS DISTINCT FROM to_user_id
            WHEN 'COMMENTED' THEN from_value IS NULL AND to_value IS NULL
                AND from_user_id IS NULL AND to_user_id IS NULL
            ELSE from_value IS NOT NULL AND to_value IS NOT NULL
                AND from_user_id IS NULL AND to_user_id IS NULL
        END
    );

CREATE INDEX request_activity_actor ON request_activity (actor_id);
CREATE INDEX request_activity_from_user ON request_activity (from_user_id);
CREATE INDEX request_activity_to_user ON request_activity (to_user_id);

CREATE UNIQUE INDEX request_types_id_project_key ON request_types (id, project_id);

ALTER TABLE service_requests
    DROP CONSTRAINT service_requests_request_type_id_fkey,
    ADD CONSTRAINT service_requests_request_type_in_same_project
        FOREIGN KEY (request_type_id, project_id) REFERENCES request_types (id, project_id)
        ON DELETE SET NULL (request_type_id);

CREATE INDEX service_requests_request_type ON service_requests (request_type_id, project_id);
