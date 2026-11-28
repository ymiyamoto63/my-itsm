CREATE TABLE project_email_channels (
    project_id      uuid PRIMARY KEY REFERENCES service_projects (id) ON DELETE CASCADE,
    address         text NOT NULL,
    request_type_id uuid NOT NULL,
    CONSTRAINT project_email_channels_address_is_lowercase CHECK (address = lower(address)),
    CONSTRAINT project_email_channels_request_type_in_same_project
        FOREIGN KEY (request_type_id, project_id) REFERENCES request_types (id, project_id)
);

CREATE UNIQUE INDEX project_email_channels_address_key ON project_email_channels (address);
CREATE INDEX project_email_channels_request_type ON project_email_channels (request_type_id, project_id);

CREATE TABLE received_mails (
    message_id  text        PRIMARY KEY,
    received_at timestamptz NOT NULL DEFAULT now()
);
