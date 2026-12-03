SELECT set_config('app.tenant_id', '00000000-0000-0000-0000-000000000001', true);
SET LOCAL ROLE "${appDatabaseUser}";

INSERT INTO teams (project_id, name, assignment)
SELECT p.id, t.name, t.assignment
FROM service_projects p
CROSS JOIN (VALUES ('ネットワーク', 'ROUND_ROBIN'), ('アカウント', 'MANUAL')) AS t (name, assignment)
WHERE p.key = 'IT'
ON CONFLICT (project_id, name) DO NOTHING;

INSERT INTO team_members (team_id, user_id)
SELECT t.id, u.id
FROM teams t
JOIN service_projects p ON p.id = t.project_id
JOIN users u ON u.email = 'agent@example.com'
WHERE p.key = 'IT' AND t.name = 'ネットワーク'
ON CONFLICT DO NOTHING;

INSERT INTO request_type_teams (request_type_id, team_id)
SELECT rt.id, t.id
FROM request_types rt
JOIN teams t ON t.project_id = rt.project_id AND t.name = 'アカウント'
JOIN service_projects p ON p.id = rt.project_id
WHERE p.key = 'IT' AND rt.name = 'アカウントの申請'
ON CONFLICT DO NOTHING;
