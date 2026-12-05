SET LOCAL ROLE "${appDatabaseUser}";

INSERT INTO sla_metrics (project_id, name, starts_on, stops_on, paused_in, position)
SELECT p.id, '着手まで', 'REQUEST_CREATED', 'WORK_STARTED', ARRAY['WAITING_FOR_CUSTOMER'], 0
FROM service_projects p
WHERE p.key = 'NET'
ON CONFLICT (project_id, name) DO NOTHING;

INSERT INTO sla_metric_goals (metric_id, priority, target_minutes)
SELECT m.id, g.priority, g.target_minutes
FROM sla_metrics m
JOIN service_projects p ON p.id = m.project_id AND p.key = 'NET'
CROSS JOIN (VALUES
    ('HIGHEST', 30),
    ('HIGH', 60),
    ('MEDIUM', 240)
) AS g (priority, target_minutes)
WHERE m.name = '着手まで'
ON CONFLICT (metric_id, priority) DO NOTHING;
