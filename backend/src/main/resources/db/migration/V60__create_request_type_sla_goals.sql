CREATE TABLE request_type_sla_goals (
    request_type_id uuid    NOT NULL REFERENCES request_types (id) ON DELETE CASCADE,
    metric          text    NOT NULL,
    priority        text    NOT NULL,
    target_minutes  integer NOT NULL,
    PRIMARY KEY (request_type_id, metric, priority),
    CONSTRAINT request_type_sla_goals_metric_is_known CHECK (metric IN ('FIRST_RESPONSE', 'RESOLUTION')),
    CONSTRAINT request_type_sla_goals_priority_is_known
        CHECK (priority IN ('HIGHEST', 'HIGH', 'MEDIUM', 'LOW', 'LOWEST')),
    CONSTRAINT request_type_sla_goals_target_fits CHECK (target_minutes BETWEEN 1 AND 60000)
);
