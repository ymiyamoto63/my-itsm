SET LOCAL ROLE "${appDatabaseUser}";

INSERT INTO department_members (department_id, user_id, role)
SELECT d.id, u.id, m.role
FROM (VALUES
    ('ネットワーク部', 'agent@example.com', 'LEAD'),
    ('クラウド部', 'agent@example.com', 'REGULAR'),
    ('クラウド部', 'admin@example.com', 'LEAD'),
    ('クラウド部', 'cloud@example.com', 'REGULAR'),
    ('セキュリティ部', 'agent@example.com', 'CONTRACT'),
    ('セキュリティ部', 'security@example.com', 'LEAD'),
    ('システム管理部', 'admin@example.com', 'LEAD'),
    ('システム管理部', 'agent@example.com', 'REGULAR')
) AS m (department, email, role)
JOIN departments d ON d.name = m.department
JOIN users u ON u.email = m.email
ON CONFLICT DO NOTHING;
