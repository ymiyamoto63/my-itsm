SET LOCAL ROLE "${appDatabaseUser}";

INSERT INTO request_type_sla_goals (request_type_id, metric, priority, target_minutes)
SELECT t.id, g.metric, g.priority, g.target_minutes
FROM support_desks p
JOIN request_types t ON t.support_desk_id = p.id AND t.name = '通信の障害'
CROSS JOIN (VALUES
    ('FIRST_RESPONSE', 'HIGHEST', 15),
    ('RESOLUTION', 'HIGHEST', 120)
) AS g (metric, priority, target_minutes)
WHERE p.key = 'NET'
ON CONFLICT (request_type_id, metric, priority) DO NOTHING;
