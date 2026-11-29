CREATE TABLE escalation_steps (
    project_id    uuid NOT NULL REFERENCES service_projects (id) ON DELETE CASCADE,
    position      int  NOT NULL CHECK (position >= 0),
    after_minutes int  NOT NULL CHECK (after_minutes BETWEEN 1 AND 1440),
    target        text NOT NULL,
    user_id       uuid REFERENCES users (id),
    PRIMARY KEY (project_id, position),
    CONSTRAINT escalation_steps_target_is_known CHECK (target IN ('NEXT_ON_CALL', 'ADMINS', 'USER')),
    CHECK ((target = 'USER') = (user_id IS NOT NULL))
);

CREATE INDEX escalation_steps_user_id_idx ON escalation_steps (user_id);

CREATE TABLE alert_escalations (
    alert_id    uuid        NOT NULL REFERENCES alerts (id) ON DELETE CASCADE,
    position    int         NOT NULL CHECK (position >= 0),
    notified_at timestamptz NOT NULL DEFAULT now(),
    PRIMARY KEY (alert_id, position)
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
        'ESCALATION_CHANGED',
        'WORKFLOW_CHANGED', 'SLA_GOALS_CHANGED', 'CUSTOMER_NOTICE_CHANGED', 'CUSTOMER_NOTICE_RESET',
        'AUTOMATION_RULE_CREATED', 'AUTOMATION_RULE_CHANGED', 'AUTOMATION_RULE_DELETED',
        'ASSET_TYPE_CREATED', 'ASSET_TYPE_CHANGED', 'ASSET_TYPE_DELETED'
    ));
