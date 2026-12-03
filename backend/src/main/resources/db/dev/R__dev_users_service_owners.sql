SET LOCAL ROLE "${appDatabaseUser}";

UPDATE services s
SET owner_id = u.id
FROM (VALUES
    ('メール', 'agent@example.com'),
    ('VPN', 'agent@example.com'),
    ('給与システム', 'admin@example.com')
) AS o (service, email)
JOIN users u ON u.email = o.email
WHERE lower(s.name) = lower(o.service) AND s.owner_id IS NULL;
