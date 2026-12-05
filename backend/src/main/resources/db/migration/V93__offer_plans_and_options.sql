CREATE TABLE service_plans (
    id          uuid PRIMARY KEY DEFAULT uuidv7(),
    service_id  uuid NOT NULL REFERENCES services (id) ON DELETE CASCADE,
    name        text NOT NULL,
    description text NOT NULL,
    position    integer NOT NULL
);

CREATE UNIQUE INDEX service_plans_name_key ON service_plans (service_id, lower(name));

CREATE TABLE service_options (
    id          uuid PRIMARY KEY DEFAULT uuidv7(),
    service_id  uuid NOT NULL REFERENCES services (id) ON DELETE CASCADE,
    name        text NOT NULL,
    description text NOT NULL
);

CREATE UNIQUE INDEX service_options_name_key ON service_options (service_id, lower(name));

CREATE TABLE service_plan_options (
    plan_id   uuid NOT NULL REFERENCES service_plans (id) ON DELETE CASCADE,
    option_id uuid NOT NULL REFERENCES service_options (id),
    PRIMARY KEY (plan_id, option_id)
);

CREATE INDEX service_plan_options_option ON service_plan_options (option_id);

INSERT INTO service_plans (service_id, name, description, position)
SELECT id, '標準', '', 0 FROM services;
