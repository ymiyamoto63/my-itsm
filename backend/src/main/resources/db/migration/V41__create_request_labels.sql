CREATE TABLE request_labels (
    request_id uuid NOT NULL REFERENCES service_requests (id) ON DELETE CASCADE,
    label      text NOT NULL CHECK (label <> '' AND length(label) <= 50 AND label !~ '\s'),
    PRIMARY KEY (request_id, label)
);

CREATE INDEX request_labels_label_idx ON request_labels (label);

ALTER TABLE saved_queue_filters ADD COLUMN labels text[] NOT NULL DEFAULT '{}';

ALTER TABLE request_activity
    DROP CONSTRAINT request_activity_kind_is_known,
    ADD CONSTRAINT request_activity_kind_is_known
        CHECK (kind IN ('STATUS_CHANGED', 'ASSIGNEE_CHANGED', 'PRIORITY_CHANGED', 'COMMENTED', 'APPROVAL_DECIDED',
                        'PROBLEM_LINKED', 'CHANGE_PLANNED', 'LABELS_CHANGED')),
    DROP CONSTRAINT request_activity_values_fit_the_kind,
    ADD CONSTRAINT request_activity_values_fit_the_kind CHECK (
        CASE kind
            WHEN 'ASSIGNEE_CHANGED' THEN from_value IS NULL AND to_value IS NULL
                AND from_user_id IS DISTINCT FROM to_user_id
            WHEN 'COMMENTED' THEN from_value IS NULL AND to_value IS NULL
                AND from_user_id IS NULL AND to_user_id IS NULL
            WHEN 'APPROVAL_DECIDED' THEN from_value IS NULL AND to_value IN ('APPROVED', 'DECLINED')
                AND from_user_id IS NULL AND to_user_id IS NULL
            WHEN 'PROBLEM_LINKED' THEN from_value IS DISTINCT FROM to_value
                AND from_user_id IS NULL AND to_user_id IS NULL
            WHEN 'CHANGE_PLANNED' THEN from_value IS NULL AND to_value IN ('LOW', 'MEDIUM', 'HIGH')
                AND from_user_id IS NULL AND to_user_id IS NULL
            WHEN 'LABELS_CHANGED' THEN from_value IS NOT NULL AND to_value IS NOT NULL
                AND from_value <> to_value AND from_user_id IS NULL AND to_user_id IS NULL
            ELSE from_value IS NOT NULL AND to_value IS NOT NULL
                AND from_user_id IS NULL AND to_user_id IS NULL
        END
    );
