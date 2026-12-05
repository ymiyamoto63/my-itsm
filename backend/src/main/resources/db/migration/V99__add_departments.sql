CREATE TABLE departments (
    id      uuid PRIMARY KEY DEFAULT uuidv7(),
    name    text NOT NULL,
    head_id uuid REFERENCES users (id) ON DELETE SET NULL
);

CREATE UNIQUE INDEX departments_name_key ON departments (lower(name));

CREATE INDEX departments_head ON departments (head_id);

CREATE TABLE department_members (
    department_id uuid NOT NULL REFERENCES departments (id) ON DELETE CASCADE,
    user_id       uuid NOT NULL REFERENCES users (id) ON DELETE CASCADE,
    PRIMARY KEY (department_id, user_id)
);

CREATE INDEX department_members_user ON department_members (user_id);

ALTER TABLE support_desks ADD COLUMN department_id uuid REFERENCES departments (id);

INSERT INTO departments (name)
SELECT name || '（' || key || '）' FROM support_desks ORDER BY key;

UPDATE support_desks d
SET department_id = m.id
FROM departments m
WHERE m.name = d.name || '（' || d.key || '）';

INSERT INTO department_members (department_id, user_id)
SELECT d.department_id, a.user_id
FROM support_desks d
JOIN support_desk_agents a ON a.support_desk_id = d.id
WHERE d.agent_access = 'LISTED'
UNION
SELECT d.department_id, u.id
FROM support_desks d
CROSS JOIN users u
WHERE d.agent_access = 'ALL_AGENTS' AND u.role = 'AGENT';

ALTER TABLE support_desks ALTER COLUMN department_id SET NOT NULL;

CREATE INDEX support_desks_department ON support_desks (department_id);

DROP TABLE support_desk_agents;

ALTER TABLE support_desks DROP COLUMN agent_access;

DELETE FROM audit_entries WHERE action = 'SUPPORT_DESK_AGENTS_CHANGED';

ALTER TABLE audit_entries
    DROP CONSTRAINT audit_entries_action_is_known,
    ADD CONSTRAINT audit_entries_action_is_known CHECK (action IN (
        'USER_INVITED', 'ACCOUNT_CHANGED', 'SIGN_UP_CHANGED', 'SERVICE_DESK_RENAMED', 'LOGO_CHANGED',
        'LOGO_REMOVED', 'CUSTOMER_COMPANY_CREATED', 'CUSTOMER_COMPANY_RENAMED', 'CUSTOMER_COMPANY_DELETED',
        'ORGANIZATION_CREATED', 'ORGANIZATION_RENAMED', 'ORGANIZATION_DELETED', 'ORGANIZATION_MOVED',
        'ORGANIZATION_MEMBER_ADDED', 'ORGANIZATION_MEMBER_REMOVED', 'SUPPORT_DESK_CREATED',
        'SUPPORT_DESK_DETAILS_CHANGED', 'PORTAL_CHANGED', 'CALENDAR_CHANGED', 'REQUEST_TYPE_CREATED',
        'REQUEST_TYPE_CHANGED', 'REQUEST_TYPE_DELETED', 'EMAIL_CHANNEL_CHANGED', 'EMAIL_CHANNEL_DELETED',
        'WEBHOOK_CREATED', 'WEBHOOK_DELETED', 'ON_CALL_CHANGED', 'ON_CALL_DELETED',
        'ALERT_INTEGRATION_CREATED', 'ALERT_INTEGRATION_DELETED', 'ESCALATION_CHANGED', 'TEAM_CREATED',
        'TEAM_CHANGED', 'TEAM_DELETED', 'STAFF_FIELDS_CHANGED', 'SLA_METRICS_CHANGED',
        'PORTAL_ACCESS_CHANGED', 'WORKFLOW_CHANGED', 'SLA_GOALS_CHANGED', 'CUSTOMER_NOTICE_CHANGED',
        'CUSTOMER_NOTICE_RESET', 'AUTOMATION_RULE_CREATED', 'AUTOMATION_RULE_CHANGED',
        'AUTOMATION_RULE_DELETED', 'ASSET_TYPE_CREATED', 'ASSET_TYPE_CHANGED', 'ASSET_TYPE_DELETED',
        'ANNOUNCEMENT_CREATED', 'ANNOUNCEMENT_CHANGED', 'ANNOUNCEMENT_DELETED', 'SERVICE_CREATED',
        'SERVICE_CHANGED', 'SERVICE_DELETED', 'CONTRACT_CREATED', 'CONTRACT_CHANGED', 'CONTRACT_DELETED',
        'DEPARTMENT_CREATED', 'DEPARTMENT_CHANGED', 'DEPARTMENT_DELETED'
    ));
