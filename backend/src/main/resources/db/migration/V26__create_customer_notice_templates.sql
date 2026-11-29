CREATE TABLE customer_notice_templates (
    project_id uuid        NOT NULL REFERENCES service_projects (id) ON DELETE CASCADE,
    event      text        NOT NULL,
    enabled    boolean     NOT NULL,
    subject    text        NOT NULL,
    body       text        NOT NULL,
    updated_at timestamptz NOT NULL DEFAULT now(),
    PRIMARY KEY (project_id, event),
    CONSTRAINT customer_notice_templates_event_is_known CHECK (event IN ('SUBMITTED', 'REPLIED', 'STATUS_CHANGED'))
);
