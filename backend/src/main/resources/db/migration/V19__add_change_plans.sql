ALTER TABLE service_requests
    ADD COLUMN change_risk text,
    ADD COLUMN planned_start timestamptz,
    ADD COLUMN planned_end timestamptz,
    ADD CONSTRAINT service_requests_change_risk_is_known CHECK (change_risk IN ('LOW', 'MEDIUM', 'HIGH')),
    ADD CONSTRAINT service_requests_change_plan_is_whole
        CHECK ((change_risk IS NULL) = (planned_start IS NULL) AND (planned_start IS NULL) = (planned_end IS NULL)),
    ADD CONSTRAINT service_requests_only_changes_are_planned
        CHECK (change_risk IS NULL OR work_category = 'CHANGE'),
    ADD CONSTRAINT service_requests_change_ends_after_it_starts CHECK (planned_end > planned_start);

CREATE INDEX service_requests_planned_start ON service_requests (planned_start) WHERE planned_start IS NOT NULL;

ALTER TABLE workflow_statuses
    ADD COLUMN approval_scope text NOT NULL DEFAULT 'EVERY_REQUEST',
    ADD CONSTRAINT workflow_statuses_approval_scope_is_known
        CHECK (approval_scope IN ('EVERY_REQUEST', 'HIGH_RISK_CHANGES'));

ALTER TABLE request_activity
    DROP CONSTRAINT request_activity_kind_is_known,
    ADD CONSTRAINT request_activity_kind_is_known
        CHECK (kind IN ('STATUS_CHANGED', 'ASSIGNEE_CHANGED', 'PRIORITY_CHANGED', 'COMMENTED', 'APPROVAL_DECIDED',
                        'PROBLEM_LINKED', 'CHANGE_PLANNED')),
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
            ELSE from_value IS NOT NULL AND to_value IS NOT NULL
                AND from_user_id IS NULL AND to_user_id IS NULL
        END
    );
