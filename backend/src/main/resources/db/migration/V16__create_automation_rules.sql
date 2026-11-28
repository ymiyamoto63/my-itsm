ALTER TABLE request_activity ALTER COLUMN actor_id DROP NOT NULL;
ALTER TABLE request_activity ADD COLUMN rule_name text;
ALTER TABLE request_activity
    ADD CONSTRAINT request_activity_has_one_actor CHECK ((actor_id IS NULL) <> (rule_name IS NULL));

CREATE TABLE automation_rules (
    id         uuid        PRIMARY KEY DEFAULT uuidv7(),
    project_id uuid        NOT NULL REFERENCES service_projects (id) ON DELETE CASCADE,
    name       text        NOT NULL,
    enabled    boolean     NOT NULL,
    fires_on   text        NOT NULL,
    conditions jsonb       NOT NULL,
    actions    jsonb       NOT NULL,
    created_at timestamptz NOT NULL DEFAULT now(),
    CONSTRAINT automation_rules_fires_on_is_known
        CHECK (fires_on IN ('REQUEST_CREATED', 'STATUS_CHANGED', 'CUSTOMER_REPLIED'))
);

CREATE INDEX automation_rules_project ON automation_rules (project_id, created_at);

CREATE TABLE automation_runs (
    id         uuid        PRIMARY KEY DEFAULT uuidv7(),
    rule_id    uuid        NOT NULL REFERENCES automation_rules (id) ON DELETE CASCADE,
    request_id uuid        NOT NULL REFERENCES service_requests (id) ON DELETE CASCADE,
    outcome    text        NOT NULL,
    detail     text        NOT NULL,
    created_at timestamptz NOT NULL DEFAULT now(),
    CONSTRAINT automation_runs_outcome_is_known CHECK (outcome IN ('SUCCEEDED', 'FAILED'))
);

CREATE INDEX automation_runs_rule ON automation_runs (rule_id, created_at DESC);
CREATE INDEX automation_runs_request ON automation_runs (request_id);
