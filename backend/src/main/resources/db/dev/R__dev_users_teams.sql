SET LOCAL ROLE "${appDatabaseUser}";

INSERT INTO teams (department_id, name, assignment)
SELECT d.id, t.name, t.assignment
FROM departments d
CROSS JOIN (VALUES ('回線', 'ROUND_ROBIN'), ('アカウント', 'MANUAL')) AS t (name, assignment)
WHERE d.name = 'ネットワーク部'
ON CONFLICT (department_id, name) DO NOTHING;

INSERT INTO team_members (team_id, user_id)
SELECT t.id, u.id
FROM teams t
JOIN departments d ON d.id = t.department_id
JOIN users u ON u.email = 'agent@example.com'
WHERE d.name = 'ネットワーク部' AND t.name = '回線'
ON CONFLICT DO NOTHING;

INSERT INTO request_type_teams (request_type_id, team_id)
SELECT rt.id, t.id
FROM request_types rt
JOIN services p ON p.id = rt.service_id
JOIN teams t ON t.department_id = p.department_id AND t.name = 'アカウント'
WHERE p.key = 'NET' AND rt.name = '監視アカウントの申請'
ON CONFLICT DO NOTHING;
