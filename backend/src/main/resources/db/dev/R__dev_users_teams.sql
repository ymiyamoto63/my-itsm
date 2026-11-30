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
