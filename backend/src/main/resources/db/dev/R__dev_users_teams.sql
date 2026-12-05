SET LOCAL ROLE "${appDatabaseUser}";

INSERT INTO teams (service_id, name, assignment)
SELECT p.id, t.name, t.assignment
FROM services p
CROSS JOIN (VALUES ('回線', 'ROUND_ROBIN'), ('アカウント', 'MANUAL')) AS t (name, assignment)
WHERE p.key = 'NET'
ON CONFLICT (service_id, name) DO NOTHING;

INSERT INTO team_members (team_id, user_id)
SELECT t.id, u.id
FROM teams t
JOIN services p ON p.id = t.service_id
JOIN users u ON u.email = 'agent@example.com'
WHERE p.key = 'NET' AND t.name = '回線'
ON CONFLICT DO NOTHING;

INSERT INTO request_type_teams (request_type_id, team_id)
SELECT rt.id, t.id
FROM request_types rt
JOIN teams t ON t.service_id = rt.service_id AND t.name = 'アカウント'
JOIN services p ON p.id = rt.service_id
WHERE p.key = 'NET' AND rt.name = '監視アカウントの申請'
ON CONFLICT DO NOTHING;
