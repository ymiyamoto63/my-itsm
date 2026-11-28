CREATE TABLE service_projects (
    id          uuid        PRIMARY KEY DEFAULT uuidv7(),
    key         text        NOT NULL,
    name        text        NOT NULL,
    description text        NOT NULL DEFAULT '',
    created_at  timestamptz NOT NULL DEFAULT now(),
    CONSTRAINT service_projects_key_shape CHECK (key ~ '^[A-Z][A-Z0-9]{1,9}$')
);

CREATE UNIQUE INDEX service_projects_key_key ON service_projects (key);

CREATE TABLE request_types (
    id          uuid        PRIMARY KEY DEFAULT uuidv7(),
    project_id  uuid        NOT NULL REFERENCES service_projects (id) ON DELETE CASCADE,
    name        text        NOT NULL,
    description text        NOT NULL DEFAULT '',
    position    integer     NOT NULL,
    created_at  timestamptz NOT NULL DEFAULT now()
);

CREATE UNIQUE INDEX request_types_project_name_key ON request_types (project_id, name);

CREATE TABLE request_type_fields (
    id              uuid    PRIMARY KEY DEFAULT uuidv7(),
    request_type_id uuid    NOT NULL REFERENCES request_types (id) ON DELETE CASCADE,
    label           text    NOT NULL,
    kind            text    NOT NULL,
    required        boolean NOT NULL,
    options         text[]  NOT NULL DEFAULT '{}',
    position        integer NOT NULL,
    CONSTRAINT request_type_fields_kind_is_known CHECK (kind IN ('SHORT_TEXT', 'LONG_TEXT', 'SELECT')),
    CONSTRAINT request_type_fields_options_only_for_select
        CHECK ((kind = 'SELECT') = (cardinality(options) > 0))
);

CREATE INDEX request_type_fields_request_type_id ON request_type_fields (request_type_id, position);
