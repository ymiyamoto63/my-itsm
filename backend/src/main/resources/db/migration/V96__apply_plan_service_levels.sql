ALTER TABLE service_requests ADD COLUMN plan_id uuid REFERENCES service_plans (id) ON DELETE SET NULL;
CREATE INDEX service_requests_plan ON service_requests (plan_id);

ALTER TABLE request_intake_services ADD COLUMN contract_id uuid REFERENCES contracts (id) ON DELETE SET NULL;
CREATE INDEX request_intake_services_contract ON request_intake_services (contract_id);

CREATE TABLE plan_sla_calendars (
    plan_id          uuid PRIMARY KEY REFERENCES service_plans (id) ON DELETE CASCADE,
    around_the_clock boolean NOT NULL
);

CREATE TABLE plan_sla_goals (
    plan_id        uuid    NOT NULL REFERENCES service_plans (id) ON DELETE CASCADE,
    metric         text    NOT NULL,
    priority       text    NOT NULL,
    target_minutes integer NOT NULL,
    PRIMARY KEY (plan_id, metric, priority),
    CONSTRAINT plan_sla_goals_metric_is_known CHECK (metric IN ('FIRST_RESPONSE', 'RESOLUTION')),
    CONSTRAINT plan_sla_goals_priority_is_known CHECK (priority IN ('HIGHEST', 'HIGH', 'MEDIUM', 'LOW', 'LOWEST')),
    CONSTRAINT plan_sla_goals_target_fits CHECK (target_minutes BETWEEN 1 AND 60000)
);

CREATE TABLE plan_sla_metric_goals (
    plan_id        uuid    NOT NULL REFERENCES service_plans (id) ON DELETE CASCADE,
    metric_name    text    NOT NULL,
    priority       text    NOT NULL,
    target_minutes integer NOT NULL,
    PRIMARY KEY (plan_id, metric_name, priority),
    CONSTRAINT plan_sla_metric_goals_priority_is_known
        CHECK (priority IN ('HIGHEST', 'HIGH', 'MEDIUM', 'LOW', 'LOWEST')),
    CONSTRAINT plan_sla_metric_goals_target_fits CHECK (target_minutes BETWEEN 1 AND 60000)
);
