SELECT set_config('app.tenant_id', '00000000-0000-0000-0000-000000000001', true);
SET LOCAL ROLE "${appDatabaseUser}";

INSERT INTO request_type_sla_goals (request_type_id, metric, priority, target_minutes)
SELECT t.id, g.metric, g.priority, g.target_minutes
FROM service_projects p
JOIN request_types t ON t.project_id = p.id AND t.name = 'PC・ソフトウェアのトラブル'
CROSS JOIN (VALUES
    ('FIRST_RESPONSE', 'HIGHEST', 15),
    ('RESOLUTION', 'HIGHEST', 120)
) AS g (metric, priority, target_minutes)
WHERE p.key = 'IT'
ON CONFLICT (request_type_id, metric, priority) DO NOTHING;
