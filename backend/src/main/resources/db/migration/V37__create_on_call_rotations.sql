CREATE TABLE on_call_rotations (
    project_id    uuid        PRIMARY KEY REFERENCES service_projects (id) ON DELETE CASCADE,
    first_handoff timestamp   NOT NULL,
    shift_days    int         NOT NULL CHECK (shift_days BETWEEN 1 AND 28),
    updated_at    timestamptz NOT NULL DEFAULT now()
);

CREATE TABLE on_call_members (
    project_id uuid NOT NULL REFERENCES on_call_rotations (project_id) ON DELETE CASCADE,
    position   int  NOT NULL CHECK (position >= 0),
    user_id    uuid NOT NULL REFERENCES users (id),
    PRIMARY KEY (project_id, position),
    UNIQUE (project_id, user_id)
);

CREATE INDEX on_call_members_user_id_idx ON on_call_members (user_id);

CREATE TABLE on_call_overrides (
    id         uuid        PRIMARY KEY DEFAULT uuidv7(),
    project_id uuid        NOT NULL REFERENCES on_call_rotations (project_id) ON DELETE CASCADE,
    user_id    uuid        NOT NULL REFERENCES users (id),
    starts_at  timestamptz NOT NULL,
    ends_at    timestamptz NOT NULL,
    CHECK (ends_at > starts_at)
);

CREATE INDEX on_call_overrides_project_id_idx ON on_call_overrides (project_id);
CREATE INDEX on_call_overrides_user_id_idx ON on_call_overrides (user_id);

ALTER TABLE audit_entries
    DROP CONSTRAINT audit_entries_action_is_known,
    ADD CONSTRAINT audit_entries_action_is_known CHECK (action IN (
        'USER_INVITED', 'ACCOUNT_CHANGED', 'SIGN_UP_CHANGED',
        'ORGANIZATION_CREATED', 'ORGANIZATION_RENAMED', 'ORGANIZATION_DELETED',
        'ORGANIZATION_MEMBER_ADDED', 'ORGANIZATION_MEMBER_REMOVED',
        'PROJECT_CREATED', 'PROJECT_DETAILS_CHANGED', 'PORTAL_CHANGED', 'CALENDAR_CHANGED',
        'REQUEST_TYPE_CREATED', 'REQUEST_TYPE_CHANGED', 'REQUEST_TYPE_DELETED',
        'EMAIL_CHANNEL_CHANGED', 'EMAIL_CHANNEL_DELETED', 'WEBHOOK_CREATED', 'WEBHOOK_DELETED',
        'ON_CALL_CHANGED', 'ON_CALL_DELETED',
        'WORKFLOW_CHANGED', 'SLA_GOALS_CHANGED', 'CUSTOMER_NOTICE_CHANGED', 'CUSTOMER_NOTICE_RESET',
        'AUTOMATION_RULE_CREATED', 'AUTOMATION_RULE_CHANGED', 'AUTOMATION_RULE_DELETED',
        'ASSET_TYPE_CREATED', 'ASSET_TYPE_CHANGED', 'ASSET_TYPE_DELETED'
    ));
