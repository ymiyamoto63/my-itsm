SET LOCAL ROLE "${appDatabaseUser}";

INSERT INTO on_call_rotations (department_id, first_handoff, shift_days)
SELECT id, '2026-11-02 09:00', 7
FROM departments
WHERE name = 'ネットワーク部'
ON CONFLICT (department_id) DO NOTHING;

INSERT INTO on_call_members (department_id, position, user_id)
SELECT d.id, m.position, u.id
FROM departments d
JOIN (VALUES (0, 'agent@example.com'), (1, 'admin@example.com')) AS m (position, email) ON true
JOIN users u ON u.email = m.email
WHERE d.name = 'ネットワーク部'
ON CONFLICT DO NOTHING;
