ALTER TABLE request_approval_approvers ADD COLUMN decided_by uuid REFERENCES users (id);

UPDATE request_approval_approvers SET decided_by = user_id WHERE approved_at IS NOT NULL;

ALTER TABLE request_approval_approvers
    ADD CONSTRAINT request_approval_approvers_decided_with_its_time CHECK ((approved_at IS NULL) = (decided_by IS NULL));

CREATE INDEX request_approval_approvers_decided_by ON request_approval_approvers (decided_by);

ALTER TABLE request_activity
    DROP CONSTRAINT request_activity_values_fit_the_kind,
    ADD CONSTRAINT request_activity_values_fit_the_kind CHECK (
        CASE kind
            WHEN 'ASSIGNEE_CHANGED' THEN from_value IS NULL AND to_value IS NULL
                AND from_user_id IS DISTINCT FROM to_user_id
            WHEN 'COMMENTED' THEN from_value IS NULL AND to_value IS NULL
                AND from_user_id IS NULL AND to_user_id IS NULL
            WHEN 'APPROVAL_DECIDED' THEN from_value IS NULL AND to_value IN ('APPROVED', 'DECLINED')
                AND from_user_id IS NULL
            WHEN 'CHANGE_PLANNED' THEN from_value IS NULL AND to_value IN ('LOW', 'MEDIUM', 'HIGH')
                AND from_user_id IS NULL AND to_user_id IS NULL
            WHEN 'LABELS_CHANGED' THEN from_value IS NOT NULL AND to_value IS NOT NULL
                AND from_value <> to_value AND from_user_id IS NULL AND to_user_id IS NULL
            WHEN 'TEAM_CHANGED' THEN from_value IS NULL AND to_value IS NULL
                AND from_name IS DISTINCT FROM to_name AND from_user_id IS NULL AND to_user_id IS NULL
            ELSE from_value IS NOT NULL AND to_value IS NOT NULL
                AND from_user_id IS NULL AND to_user_id IS NULL
        END
    );
