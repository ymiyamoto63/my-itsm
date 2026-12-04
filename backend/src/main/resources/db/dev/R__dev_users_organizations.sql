SET LOCAL ROLE "${appDatabaseUser}";

INSERT INTO customer_companies (name)
VALUES ('サンプル商事'), ('サンプル工業')
ON CONFLICT (lower(name)) DO NOTHING;

INSERT INTO organizations (name, company_id)
SELECT o.name, c.id
FROM (VALUES
    ('サンプル商事', 'サンプル商事'),
    ('サンプル商事 大阪支店', 'サンプル商事'),
    ('サンプル工業', 'サンプル工業')
) AS o (name, company_name)
JOIN customer_companies c ON c.name = o.company_name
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
