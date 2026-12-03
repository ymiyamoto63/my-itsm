DO $$
BEGIN
    PERFORM set_config('app.tenant_id', '00000000-0000-0000-0000-000000000001', true);
    PERFORM set_config('app.service_accounts', 'all', true);
    IF NOT EXISTS (SELECT 1 FROM users) THEN
        UPDATE tenants SET status = 'SUSPENDED' WHERE id = '00000000-0000-0000-0000-000000000001';
        PERFORM delete_tenant('00000000-0000-0000-0000-000000000001');
    END IF;
END $$;
