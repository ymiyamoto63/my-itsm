SET LOCAL ROLE "${appDatabaseUser}";

INSERT INTO sla_metrics (service_id, name, starts_on, stops_on, paused_in, position)
SELECT p.id, m.name, 'REQUEST_CREATED', m.stops_on, m.paused_in, m.position
FROM services p
CROSS JOIN (VALUES
    ('初回応答', 'FIRST_REPLY', ARRAY[]::text[], 0),
    ('解決', 'RESOLVED', ARRAY['WAITING_FOR_CUSTOMER'], 1)
) AS m (name, stops_on, paused_in, position)
WHERE p.key IN ('NET', 'CLD', 'SEC', 'SYS')
ON CONFLICT (service_id, name) DO NOTHING;

INSERT INTO sla_metric_goals (metric_id, priority, target_minutes)
SELECT m.id, g.priority, g.target_minutes
FROM services p
JOIN sla_metrics m ON m.service_id = p.id
JOIN (VALUES
    ('初回応答', 'HIGHEST', 30), ('初回応答', 'HIGH', 60), ('初回応答', 'MEDIUM', 240),
    ('初回応答', 'LOW', 480), ('初回応答', 'LOWEST', 960),
    ('解決', 'HIGHEST', 240), ('解決', 'HIGH', 480), ('解決', 'MEDIUM', 960),
    ('解決', 'LOW', 2400), ('解決', 'LOWEST', 4800)
) AS g (metric, priority, target_minutes) ON g.metric = m.name
WHERE p.key IN ('NET', 'CLD', 'SEC', 'SYS')
ON CONFLICT (metric_id, priority) DO NOTHING;

INSERT INTO sla_metrics (service_id, name, starts_on, stops_on, paused_in, position)
SELECT p.id, '着手まで', 'REQUEST_CREATED', 'WORK_STARTED', ARRAY['WAITING_FOR_CUSTOMER'], 2
FROM services p
WHERE p.key = 'NET'
ON CONFLICT (service_id, name) DO NOTHING;

INSERT INTO sla_metric_goals (metric_id, priority, target_minutes)
SELECT m.id, g.priority, g.target_minutes
FROM sla_metrics m
JOIN services p ON p.id = m.service_id AND p.key = 'NET'
CROSS JOIN (VALUES
    ('HIGHEST', 30),
    ('HIGH', 60),
    ('MEDIUM', 240)
) AS g (priority, target_minutes)
WHERE m.name = '着手まで'
ON CONFLICT (metric_id, priority) DO NOTHING;
