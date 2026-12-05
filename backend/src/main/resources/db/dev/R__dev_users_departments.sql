SET LOCAL ROLE "${appDatabaseUser}";

INSERT INTO department_members (department_id, user_id)
SELECT d.id, u.id
FROM (VALUES
    ('ネットワーク部', 'agent@example.com'),
    ('クラウド部', 'agent@example.com'),
    ('クラウド部', 'admin@example.com'),
    ('セキュリティ部', 'agent@example.com')
) AS m (department, email)
JOIN departments d ON d.name = m.department
JOIN users u ON u.email = m.email
ON CONFLICT DO NOTHING;

UPDATE departments d
SET head_id = u.id
FROM users u
WHERE d.name = 'ネットワーク部' AND u.email = 'agent@example.com' AND d.head_id IS NULL;
