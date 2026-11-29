CREATE TABLE alert_integrations (
    id               uuid        PRIMARY KEY DEFAULT uuidv7(),
    project_id       uuid        NOT NULL REFERENCES service_projects (id) ON DELETE CASCADE,
    name             text        NOT NULL,
    token_hash       text        NOT NULL UNIQUE,
    created_by       uuid        NOT NULL REFERENCES users (id),
    created_at       timestamptz NOT NULL DEFAULT now(),
    last_received_at timestamptz
);

CREATE INDEX alert_integrations_project_id_idx ON alert_integrations (project_id);
CREATE INDEX alert_integrations_created_by_idx ON alert_integrations (created_by);

CREATE TABLE alerts (
    id               uuid        PRIMARY KEY DEFAULT uuidv7(),
    project_id       uuid        NOT NULL REFERENCES service_projects (id) ON DELETE CASCADE,
    integration_id   uuid        REFERENCES alert_integrations (id) ON DELETE SET NULL,
    alias            text,
    message          text        NOT NULL,
    description      text        NOT NULL DEFAULT '',
    priority         text        NOT NULL,
    status           text        NOT NULL DEFAULT 'OPEN',
    occurrences      int         NOT NULL DEFAULT 1 CHECK (occurrences >= 1),
    created_at       timestamptz NOT NULL DEFAULT now(),
    last_occurred_at timestamptz NOT NULL DEFAULT now(),
    responder_id     uuid        REFERENCES users (id),
    acknowledged_by  uuid        REFERENCES users (id),
    acknowledged_at  timestamptz,
    closed_by        uuid        REFERENCES users (id),
    closed_at        timestamptz,
    request_id       uuid        REFERENCES service_requests (id) ON DELETE SET NULL,
    CONSTRAINT alerts_priority_is_known CHECK (priority IN ('HIGHEST', 'HIGH', 'MEDIUM', 'LOW', 'LOWEST')),
    CONSTRAINT alerts_status_is_known CHECK (status IN ('OPEN', 'ACKNOWLEDGED', 'CLOSED')),
    CHECK ((status = 'CLOSED') = (closed_at IS NOT NULL)),
    CHECK ((acknowledged_at IS NULL) = (acknowledged_by IS NULL))
);

CREATE INDEX alerts_project_id_status_idx ON alerts (project_id, status);
CREATE INDEX alerts_integration_id_idx ON alerts (integration_id);
CREATE UNIQUE INDEX alerts_open_alias_idx ON alerts (integration_id, alias) WHERE status <> 'CLOSED';
CREATE INDEX alerts_responder_id_idx ON alerts (responder_id);
CREATE INDEX alerts_acknowledged_by_idx ON alerts (acknowledged_by);
CREATE INDEX alerts_closed_by_idx ON alerts (closed_by);
CREATE INDEX alerts_request_id_idx ON alerts (request_id);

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
        'WORKFLOW_CHANGED', 'SLA_GOALS_CHANGED', 'CUSTOMER_NOTICE_CHANGED', 'CUSTOMER_NOTICE_RESET',
        'AUTOMATION_RULE_CREATED', 'AUTOMATION_RULE_CHANGED', 'AUTOMATION_RULE_DELETED',
        'ASSET_TYPE_CREATED', 'ASSET_TYPE_CHANGED', 'ASSET_TYPE_DELETED'
    ));
