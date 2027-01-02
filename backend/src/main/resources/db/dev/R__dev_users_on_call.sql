SET LOCAL ROLE "${appDatabaseUser}";

INSERT INTO on_call_rotations (department_id, first_handoff, shift_days)
SELECT id, '2026-11-02 09:00', 7
FROM departments
WHERE name = 'ネットワーク部'
ON CONFLICT (department_id) DO NOTHING;

-- why: 作り直さない DB (デモ環境など) に残る、2026-12 の整理の前の当番を外す
DELETE FROM on_call_members m
USING users u
WHERE u.id = m.user_id
  AND u.email IN ('agent@example.com', 'cloud@example.com', 'security@example.com');

INSERT INTO on_call_members (department_id, position, user_id)
SELECT d.id, m.position, u.id
FROM departments d
JOIN (VALUES (0, 'network.lead@example.com'), (1, 'network.regular@example.com')) AS m (position, email) ON true
JOIN users u ON u.email = m.email
WHERE d.name = 'ネットワーク部'
ON CONFLICT DO NOTHING;
