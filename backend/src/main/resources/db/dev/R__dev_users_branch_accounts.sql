SELECT set_config('app.tenant_id', '00000000-0000-0000-0000-000000000001', true);
SET LOCAL ROLE "${appDatabaseUser}";

INSERT INTO sites (name) VALUES ('東京'), ('大阪')
ON CONFLICT (tenant_id, lower(name)) DO NOTHING;

INSERT INTO departments (name) VALUES ('情報システム部')
ON CONFLICT (tenant_id, lower(name)) DO NOTHING;

INSERT INTO service_accounts (name, site_id)
SELECT '大阪', id FROM sites WHERE name = '大阪'
ON CONFLICT (tenant_id, lower(name)) DO NOTHING;

INSERT INTO service_account_members (service_account_id, user_id)
SELECT s.id, u.id
FROM service_accounts s
JOIN users u ON u.email IN ('agent@example.com', 'customer3@example.com')
WHERE s.name = '大阪'
ON CONFLICT DO NOTHING;

DELETE FROM service_account_members m
USING service_accounts s, users u
WHERE m.service_account_id = s.id AND m.user_id = u.id
  AND s.is_default AND u.email = 'customer3@example.com';
