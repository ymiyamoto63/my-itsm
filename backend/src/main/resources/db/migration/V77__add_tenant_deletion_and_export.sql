CREATE FUNCTION delete_tenant(tenant uuid) RETURNS boolean
LANGUAGE plpgsql SECURITY DEFINER SET search_path = public AS $$
DECLARE
    tenant_table text;
    blocked integer;
BEGIN
    IF NOT EXISTS (SELECT 1 FROM tenants WHERE id = tenant AND status = 'SUSPENDED') THEN
        RETURN false;
    END IF;
    PERFORM set_config('app.tenant_id', tenant::text, true);
    PERFORM set_config('app.service_accounts', 'all', true);
    FOR pass IN 1..100 LOOP
        blocked := 0;
        FOR tenant_table IN
            SELECT c.table_name
            FROM information_schema.columns c
            JOIN information_schema.tables t ON t.table_schema = c.table_schema AND t.table_name = c.table_name
            WHERE c.table_schema = 'public' AND c.column_name = 'tenant_id' AND t.table_type = 'BASE TABLE'
            ORDER BY c.table_name
        LOOP
            BEGIN
                EXECUTE format('DELETE FROM %I WHERE tenant_id = $1', tenant_table) USING tenant;
            EXCEPTION WHEN foreign_key_violation THEN
                blocked := blocked + 1;
            END;
        END LOOP;
        EXIT WHEN blocked = 0;
    END LOOP;
    IF blocked > 0 THEN
        RAISE EXCEPTION 'the rows of tenant % could not all be deleted', tenant;
    END IF;
    DELETE FROM tenants WHERE id = tenant;
    RETURN true;
END
$$;

REVOKE ALL ON FUNCTION delete_tenant(uuid) FROM PUBLIC;

ALTER TABLE audit_entries
    DROP CONSTRAINT audit_entries_action_is_known,
    ADD CONSTRAINT audit_entries_action_is_known CHECK (action IN (
        'USER_INVITED', 'ACCOUNT_CHANGED', 'SIGN_UP_CHANGED',
        'TENANT_RENAMED', 'TENANT_LOGO_CHANGED', 'TENANT_LOGO_REMOVED', 'TENANT_EXPORTED',
        'ORGANIZATION_CREATED', 'ORGANIZATION_RENAMED', 'ORGANIZATION_DELETED',
        'ORGANIZATION_MEMBER_ADDED', 'ORGANIZATION_MEMBER_REMOVED',
        'SERVICE_ACCOUNT_CREATED', 'SERVICE_ACCOUNT_CHANGED', 'SERVICE_ACCOUNT_DELETED',
        'SERVICE_ACCOUNT_MEMBER_ADDED', 'SERVICE_ACCOUNT_MEMBER_REMOVED', 'SITES_CHANGED', 'DEPARTMENTS_CHANGED',
        'PROJECT_CREATED', 'PROJECT_DETAILS_CHANGED', 'PORTAL_CHANGED', 'CALENDAR_CHANGED',
        'REQUEST_TYPE_CREATED', 'REQUEST_TYPE_CHANGED', 'REQUEST_TYPE_DELETED',
        'EMAIL_CHANNEL_CHANGED', 'EMAIL_CHANNEL_DELETED', 'WEBHOOK_CREATED', 'WEBHOOK_DELETED',
        'ON_CALL_CHANGED', 'ON_CALL_DELETED', 'ALERT_INTEGRATION_CREATED', 'ALERT_INTEGRATION_DELETED',
        'ESCALATION_CHANGED', 'TEAM_CREATED', 'TEAM_CHANGED', 'TEAM_DELETED', 'STAFF_FIELDS_CHANGED',
        'SLA_METRICS_CHANGED', 'PORTAL_ACCESS_CHANGED', 'PROJECT_AGENTS_CHANGED',
        'WORKFLOW_CHANGED', 'SLA_GOALS_CHANGED', 'CUSTOMER_NOTICE_CHANGED', 'CUSTOMER_NOTICE_RESET',
        'AUTOMATION_RULE_CREATED', 'AUTOMATION_RULE_CHANGED', 'AUTOMATION_RULE_DELETED',
        'ASSET_TYPE_CREATED', 'ASSET_TYPE_CHANGED', 'ASSET_TYPE_DELETED',
        'ANNOUNCEMENT_CREATED', 'ANNOUNCEMENT_CHANGED', 'ANNOUNCEMENT_DELETED',
        'SERVICE_CREATED', 'SERVICE_CHANGED', 'SERVICE_DELETED'
    ));
