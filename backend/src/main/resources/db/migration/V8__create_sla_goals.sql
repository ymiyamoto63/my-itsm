CREATE TABLE project_sla_goals (
    project_id     uuid    NOT NULL REFERENCES service_projects (id) ON DELETE CASCADE,
    metric         text    NOT NULL,
    priority       text    NOT NULL,
    target_minutes integer NOT NULL,
    PRIMARY KEY (project_id, metric, priority),
    CONSTRAINT project_sla_goals_metric_is_known CHECK (metric IN ('FIRST_RESPONSE', 'RESOLUTION')),
    CONSTRAINT project_sla_goals_priority_is_known CHECK (priority IN ('HIGHEST', 'HIGH', 'MEDIUM', 'LOW', 'LOWEST')),
    CONSTRAINT project_sla_goals_target_fits CHECK (target_minutes BETWEEN 1 AND 60000)
);

INSERT INTO project_sla_goals (project_id, metric, priority, target_minutes)
SELECT p.id, g.metric, g.priority, g.target_minutes
FROM service_projects p
CROSS JOIN (VALUES
    ('FIRST_RESPONSE', 'HIGHEST', 30), ('FIRST_RESPONSE', 'HIGH', 60), ('FIRST_RESPONSE', 'MEDIUM', 240),
    ('FIRST_RESPONSE', 'LOW', 480), ('FIRST_RESPONSE', 'LOWEST', 960),
    ('RESOLUTION', 'HIGHEST', 240), ('RESOLUTION', 'HIGH', 480), ('RESOLUTION', 'MEDIUM', 960),
    ('RESOLUTION', 'LOW', 2400), ('RESOLUTION', 'LOWEST', 4800)
) AS g (metric, priority, target_minutes);
