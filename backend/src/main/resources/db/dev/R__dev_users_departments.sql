SET LOCAL ROLE "${appDatabaseUser}";

INSERT INTO department_members (department_id, user_id, role)
SELECT d.id, u.id, m.role
FROM (VALUES
    ('システム管理部', 'admin@example.com', 'LEAD'),
    ('システム管理部', 'system.regular@example.com', 'REGULAR'),
    ('ネットワーク部', 'network.lead@example.com', 'LEAD'),
    ('ネットワーク部', 'network.regular@example.com', 'REGULAR'),
    ('ネットワーク部', 'network.contract@example.com', 'CONTRACT'),
    ('クラウド部', 'cloud.lead@example.com', 'LEAD'),
    ('クラウド部', 'cloud.regular@example.com', 'REGULAR'),
    ('クラウド部', 'cloud.contract@example.com', 'CONTRACT'),
    ('セキュリティ部', 'security.lead@example.com', 'LEAD'),
    ('セキュリティ部', 'security.regular@example.com', 'REGULAR'),
    ('セキュリティ部', 'security.contract@example.com', 'CONTRACT')
) AS m (department, email, role)
JOIN departments d ON d.name = m.department
JOIN users u ON u.email = m.email
ON CONFLICT DO NOTHING;

-- why: 作り直さない DB (デモ環境など) に残る、2026-12 の整理の前の所属を外す
DELETE FROM department_members m
USING users u, departments d
WHERE u.id = m.user_id AND d.id = m.department_id
  AND (u.email IN ('agent@example.com', 'cloud@example.com', 'security@example.com')
       OR (u.email = 'admin@example.com' AND d.name = 'クラウド部'));
