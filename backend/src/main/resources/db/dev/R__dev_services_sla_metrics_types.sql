SET LOCAL ROLE "${appDatabaseUser}";

INSERT INTO request_type_sla_goals (request_type_id, metric_id, priority, target_minutes)
SELECT t.id, m.id, g.priority, g.target_minutes
FROM services p
JOIN request_types t ON t.service_id = p.id AND t.name = '通信の障害'
JOIN (VALUES
    ('初回応答', 'HIGHEST', 15),
    ('解決', 'HIGHEST', 120)
) AS g (metric, priority, target_minutes) ON true
JOIN sla_metrics m ON m.service_id = p.id AND m.name = g.metric
WHERE p.key = 'NET'
ON CONFLICT (request_type_id, metric_id, priority) DO NOTHING;
