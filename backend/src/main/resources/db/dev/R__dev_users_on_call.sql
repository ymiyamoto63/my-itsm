SET LOCAL ROLE "${appDatabaseUser}";

INSERT INTO on_call_rotations (support_desk_id, first_handoff, shift_days)
SELECT id, '2026-11-02 09:00', 7
FROM support_desks
WHERE key = 'NET'
ON CONFLICT (support_desk_id) DO NOTHING;

INSERT INTO on_call_members (support_desk_id, position, user_id)
SELECT p.id, m.position, u.id
FROM support_desks p
JOIN (VALUES (0, 'agent@example.com'), (1, 'admin@example.com')) AS m (position, email) ON true
JOIN users u ON u.email = m.email
WHERE p.key = 'NET'
ON CONFLICT DO NOTHING;
