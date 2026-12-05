SET LOCAL ROLE "${appDatabaseUser}";

INSERT INTO on_call_rotations (service_id, first_handoff, shift_days)
SELECT id, '2026-11-02 09:00', 7
FROM services
WHERE key = 'NET'
ON CONFLICT (service_id) DO NOTHING;

INSERT INTO on_call_members (service_id, position, user_id)
SELECT p.id, m.position, u.id
FROM services p
JOIN (VALUES (0, 'agent@example.com'), (1, 'admin@example.com')) AS m (position, email) ON true
JOIN users u ON u.email = m.email
WHERE p.key = 'NET'
ON CONFLICT DO NOTHING;
