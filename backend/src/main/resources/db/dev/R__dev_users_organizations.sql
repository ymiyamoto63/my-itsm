SELECT set_config('app.tenant_id', '00000000-0000-0000-0000-000000000001', true);
SELECT set_config('app.service_accounts', 'all', true);
SET LOCAL ROLE "${appDatabaseUser}";

INSERT INTO organizations (name, service_account_id)
SELECT '営業部', id FROM service_accounts WHERE is_default
ON CONFLICT (tenant_id, service_account_id, lower(name)) DO NOTHING;

INSERT INTO organization_members (organization_id, user_id)
SELECT o.id, u.id
FROM organizations o
JOIN users u ON u.email IN ('customer@example.com', 'customer2@example.com')
WHERE o.name = '営業部'
ON CONFLICT DO NOTHING;
