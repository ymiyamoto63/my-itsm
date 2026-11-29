CREATE TABLE request_webhooks (
    id               uuid        PRIMARY KEY DEFAULT uuidv7(),
    project_id       uuid        NOT NULL REFERENCES service_projects (id) ON DELETE CASCADE,
    request_type_id  uuid        NOT NULL,
    name             text        NOT NULL,
    token_hash       text        NOT NULL UNIQUE,
    reporter_id      uuid        NOT NULL REFERENCES users (id),
    created_at       timestamptz NOT NULL DEFAULT now(),
    last_received_at timestamptz,
    CONSTRAINT request_webhooks_request_type_in_same_project
        FOREIGN KEY (request_type_id, project_id) REFERENCES request_types (id, project_id)
);

CREATE INDEX request_webhooks_project_id_idx ON request_webhooks (project_id);
CREATE INDEX request_webhooks_request_type ON request_webhooks (request_type_id, project_id);
CREATE INDEX request_webhooks_reporter_id_idx ON request_webhooks (reporter_id);

CREATE TABLE webhook_alerts (
    webhook_id uuid NOT NULL REFERENCES request_webhooks (id) ON DELETE CASCADE,
    alert_key  text NOT NULL,
    request_id uuid NOT NULL REFERENCES service_requests (id) ON DELETE CASCADE,
    PRIMARY KEY (webhook_id, alert_key)
);

CREATE INDEX webhook_alerts_request_id_idx ON webhook_alerts (request_id);

ALTER TABLE audit_entries
    DROP CONSTRAINT audit_entries_action_is_known,
    ADD CONSTRAINT audit_entries_action_is_known CHECK (action IN (
        'USER_INVITED', 'ACCOUNT_CHANGED', 'SIGN_UP_CHANGED',
        'ORGANIZATION_CREATED', 'ORGANIZATION_RENAMED', 'ORGANIZATION_DELETED',
        'ORGANIZATION_MEMBER_ADDED', 'ORGANIZATION_MEMBER_REMOVED',
        'PROJECT_CREATED', 'PROJECT_DETAILS_CHANGED', 'PORTAL_CHANGED', 'CALENDAR_CHANGED',
        'REQUEST_TYPE_CREATED', 'REQUEST_TYPE_CHANGED', 'REQUEST_TYPE_DELETED',
        'EMAIL_CHANNEL_CHANGED', 'EMAIL_CHANNEL_DELETED', 'WEBHOOK_CREATED', 'WEBHOOK_DELETED',
        'WORKFLOW_CHANGED', 'SLA_GOALS_CHANGED', 'CUSTOMER_NOTICE_CHANGED', 'CUSTOMER_NOTICE_RESET',
        'AUTOMATION_RULE_CREATED', 'AUTOMATION_RULE_CHANGED', 'AUTOMATION_RULE_DELETED',
        'ASSET_TYPE_CREATED', 'ASSET_TYPE_CHANGED', 'ASSET_TYPE_DELETED'
    ));
