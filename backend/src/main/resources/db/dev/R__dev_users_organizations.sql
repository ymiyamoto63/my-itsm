SET LOCAL ROLE "${appDatabaseUser}";

INSERT INTO organizations (name)
VALUES ('サンプル商事'), ('サンプル工業')
ON CONFLICT (lower(name)) DO NOTHING;

INSERT INTO organization_members (organization_id, user_id)
SELECT o.id, u.id
FROM organizations o
JOIN (VALUES
    ('サンプル商事', 'customer@example.com'),
    ('サンプル商事', 'customer2@example.com'),
    ('サンプル工業', 'customer3@example.com')
) AS m (organization_name, email) ON m.organization_name = o.name
JOIN users u ON u.email = m.email
ON CONFLICT DO NOTHING;
