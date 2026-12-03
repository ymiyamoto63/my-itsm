ALTER TABLE site_settings RENAME TO sign_up_settings;
ALTER TABLE sign_up_settings RENAME CONSTRAINT site_settings_pkey TO sign_up_settings_pkey;
ALTER TABLE sign_up_settings RENAME CONSTRAINT site_settings_tenant_id_fkey TO sign_up_settings_tenant_id_fkey;
ALTER INDEX site_settings_tenant_id_idx RENAME TO sign_up_settings_tenant_id_idx;

ALTER TABLE tenants ADD COLUMN name text;
UPDATE tenants SET name = slug;
ALTER TABLE tenants ALTER COLUMN name SET NOT NULL;
ALTER TABLE tenants ADD CONSTRAINT tenants_name_is_not_blank CHECK (btrim(name) <> '');

DROP FUNCTION create_tenant(text);

CREATE FUNCTION create_tenant(slug text, name text) RETURNS uuid
LANGUAGE sql SECURITY DEFINER SET search_path = public AS $$
    INSERT INTO tenants (slug, name) VALUES (slug, name) ON CONFLICT DO NOTHING RETURNING id
$$;

CREATE FUNCTION rename_current_tenant(new_name text) RETURNS void
LANGUAGE sql SECURITY DEFINER SET search_path = public AS $$
    UPDATE tenants SET name = new_name WHERE id = current_setting('app.tenant_id')::uuid
$$;

REVOKE ALL ON FUNCTION create_tenant(text, text) FROM PUBLIC;
REVOKE ALL ON FUNCTION rename_current_tenant(text) FROM PUBLIC;

CREATE TABLE tenant_logos (
    tenant_id  uuid PRIMARY KEY DEFAULT current_setting('app.tenant_id')::uuid REFERENCES tenants (id),
    image      bytea NOT NULL,
    updated_at timestamptz NOT NULL DEFAULT now()
);

ALTER TABLE tenant_logos ENABLE ROW LEVEL SECURITY;
ALTER TABLE tenant_logos FORCE ROW LEVEL SECURITY;
CREATE POLICY tenant_isolation ON tenant_logos
    USING (tenant_id = current_setting('app.tenant_id')::uuid)
    WITH CHECK (tenant_id = current_setting('app.tenant_id')::uuid);

ALTER TABLE audit_entries
    DROP CONSTRAINT audit_entries_action_is_known,
    ADD CONSTRAINT audit_entries_action_is_known CHECK (action IN (
        'USER_INVITED', 'ACCOUNT_CHANGED', 'SIGN_UP_CHANGED',
        'TENANT_RENAMED', 'TENANT_LOGO_CHANGED', 'TENANT_LOGO_REMOVED',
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
