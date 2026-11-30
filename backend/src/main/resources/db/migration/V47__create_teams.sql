CREATE TABLE teams (
    id         uuid PRIMARY KEY DEFAULT uuidv7(),
    project_id uuid NOT NULL REFERENCES service_projects (id) ON DELETE CASCADE,
    name       text NOT NULL,
    UNIQUE (project_id, name)
);

CREATE TABLE team_members (
    team_id uuid NOT NULL REFERENCES teams (id) ON DELETE CASCADE,
    user_id uuid NOT NULL REFERENCES users (id) ON DELETE CASCADE,
    PRIMARY KEY (team_id, user_id)
);

CREATE INDEX team_members_user_id_idx ON team_members (user_id);

ALTER TABLE service_requests ADD COLUMN team_id uuid REFERENCES teams (id) ON DELETE SET NULL;

CREATE INDEX service_requests_team_id_idx ON service_requests (team_id);

ALTER TABLE saved_queue_filters ADD COLUMN team_ids uuid[] NOT NULL DEFAULT '{}';

ALTER TABLE request_activity
    DROP CONSTRAINT request_activity_kind_is_known,
    ADD CONSTRAINT request_activity_kind_is_known
        CHECK (kind IN ('STATUS_CHANGED', 'ASSIGNEE_CHANGED', 'PRIORITY_CHANGED', 'COMMENTED', 'APPROVAL_DECIDED',
                        'PROBLEM_LINKED', 'CHANGE_PLANNED', 'LABELS_CHANGED', 'TEAM_CHANGED')),
    DROP CONSTRAINT request_activity_status_changes_have_names,
    ADD CONSTRAINT request_activity_names_fit_the_kind CHECK (
        CASE kind
            WHEN 'STATUS_CHANGED' THEN from_name IS NOT NULL AND to_name IS NOT NULL
            WHEN 'TEAM_CHANGED' THEN true
            ELSE from_name IS NULL AND to_name IS NULL
        END
    ),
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
            WHEN 'TEAM_CHANGED' THEN from_value IS NULL AND to_value IS NULL
                AND from_name IS DISTINCT FROM to_name AND from_user_id IS NULL AND to_user_id IS NULL
            ELSE from_value IS NOT NULL AND to_value IS NOT NULL
                AND from_user_id IS NULL AND to_user_id IS NULL
        END
    );

ALTER TABLE audit_entries
    DROP CONSTRAINT audit_entries_action_is_known,
    ADD CONSTRAINT audit_entries_action_is_known CHECK (action IN (
        'USER_INVITED', 'ACCOUNT_CHANGED', 'SIGN_UP_CHANGED',
        'ORGANIZATION_CREATED', 'ORGANIZATION_RENAMED', 'ORGANIZATION_DELETED',
        'ORGANIZATION_MEMBER_ADDED', 'ORGANIZATION_MEMBER_REMOVED',
        'PROJECT_CREATED', 'PROJECT_DETAILS_CHANGED', 'PORTAL_CHANGED', 'CALENDAR_CHANGED',
        'REQUEST_TYPE_CREATED', 'REQUEST_TYPE_CHANGED', 'REQUEST_TYPE_DELETED',
        'EMAIL_CHANNEL_CHANGED', 'EMAIL_CHANNEL_DELETED', 'WEBHOOK_CREATED', 'WEBHOOK_DELETED',
        'ON_CALL_CHANGED', 'ON_CALL_DELETED', 'ALERT_INTEGRATION_CREATED', 'ALERT_INTEGRATION_DELETED',
        'ESCALATION_CHANGED', 'TEAM_CREATED', 'TEAM_CHANGED', 'TEAM_DELETED',
        'WORKFLOW_CHANGED', 'SLA_GOALS_CHANGED', 'CUSTOMER_NOTICE_CHANGED', 'CUSTOMER_NOTICE_RESET',
        'AUTOMATION_RULE_CREATED', 'AUTOMATION_RULE_CHANGED', 'AUTOMATION_RULE_DELETED',
        'ASSET_TYPE_CREATED', 'ASSET_TYPE_CHANGED', 'ASSET_TYPE_DELETED'
    ));
