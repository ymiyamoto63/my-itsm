SELECT set_config('app.tenant_id', '00000000-0000-0000-0000-000000000001', true);
SET LOCAL ROLE "${appDatabaseUser}";

INSERT INTO on_call_rotations (project_id, first_handoff, shift_days)
SELECT id, '2026-11-02 09:00', 7
FROM service_projects
WHERE key = 'IT'
ON CONFLICT (project_id) DO NOTHING;

INSERT INTO on_call_members (project_id, position, user_id)
SELECT p.id, m.position, u.id
FROM service_projects p
JOIN (VALUES (0, 'agent@example.com'), (1, 'admin@example.com')) AS m (position, email) ON true
JOIN users u ON u.email = m.email
WHERE p.key = 'IT'
ON CONFLICT DO NOTHING;
