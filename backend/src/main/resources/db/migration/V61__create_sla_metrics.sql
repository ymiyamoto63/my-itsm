CREATE TABLE sla_metrics (
    id         uuid PRIMARY KEY DEFAULT uuidv7(),
    project_id uuid    NOT NULL REFERENCES service_projects (id) ON DELETE CASCADE,
    name       text    NOT NULL,
    starts_on  text    NOT NULL CONSTRAINT sla_metrics_starts_on_is_known
        CHECK (starts_on IN ('REQUEST_CREATED', 'WORK_STARTED')),
    stops_on   text    NOT NULL CONSTRAINT sla_metrics_stops_on_is_known
        CHECK (stops_on IN ('FIRST_REPLY', 'WORK_STARTED', 'RESOLVED')),
    paused_in  text[]  NOT NULL DEFAULT '{}' CONSTRAINT sla_metrics_paused_in_is_known
        CHECK (paused_in <@ ARRAY['WAITING_FOR_SUPPORT', 'IN_PROGRESS', 'WAITING_FOR_CUSTOMER', 'RESOLVED', 'CLOSED']),
    position   integer NOT NULL,
    CONSTRAINT sla_metrics_project_id_name_key UNIQUE (project_id, name)
);

CREATE TABLE sla_metric_goals (
    metric_id      uuid    NOT NULL REFERENCES sla_metrics (id) ON DELETE CASCADE,
    priority       text    NOT NULL CONSTRAINT sla_metric_goals_priority_is_known
        CHECK (priority IN ('HIGHEST', 'HIGH', 'MEDIUM', 'LOW', 'LOWEST')),
    target_minutes integer NOT NULL CONSTRAINT sla_metric_goals_target_fits CHECK (target_minutes BETWEEN 1 AND 60000),
    PRIMARY KEY (metric_id, priority)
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
        'ESCALATION_CHANGED', 'TEAM_CREATED', 'TEAM_CHANGED', 'TEAM_DELETED', 'STAFF_FIELDS_CHANGED',
        'SLA_METRICS_CHANGED',
        'WORKFLOW_CHANGED', 'SLA_GOALS_CHANGED', 'CUSTOMER_NOTICE_CHANGED', 'CUSTOMER_NOTICE_RESET',
        'AUTOMATION_RULE_CREATED', 'AUTOMATION_RULE_CHANGED', 'AUTOMATION_RULE_DELETED',
        'ASSET_TYPE_CREATED', 'ASSET_TYPE_CHANGED', 'ASSET_TYPE_DELETED',
        'ANNOUNCEMENT_CREATED', 'ANNOUNCEMENT_CHANGED', 'ANNOUNCEMENT_DELETED',
        'SERVICE_CREATED', 'SERVICE_CHANGED', 'SERVICE_DELETED'
    ));
