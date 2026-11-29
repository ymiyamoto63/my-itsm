ALTER TABLE service_projects
    ADD COLUMN portal_greeting text NOT NULL DEFAULT '',
    ADD COLUMN portal_color    text NOT NULL DEFAULT 'BLUE',
    ADD CONSTRAINT service_projects_portal_color_is_known
        CHECK (portal_color IN ('BLUE', 'TEAL', 'GREEN', 'VIOLET', 'ROSE', 'AMBER'));

ALTER TABLE request_type_fields
    ADD COLUMN shown_when_position integer,
    ADD COLUMN shown_when_option   text,
    ADD CONSTRAINT request_type_fields_condition_is_whole
        CHECK ((shown_when_position IS NULL) = (shown_when_option IS NULL)),
    ADD CONSTRAINT request_type_fields_condition_looks_back
        CHECK (shown_when_position IS NULL OR (shown_when_position >= 0 AND shown_when_position < position));
