CREATE TABLE sites (
    id        uuid PRIMARY KEY DEFAULT uuidv7(),
    tenant_id uuid NOT NULL DEFAULT current_setting('app.tenant_id')::uuid REFERENCES tenants (id),
    name      text NOT NULL,
    CONSTRAINT sites_name_is_not_blank CHECK (btrim(name) <> ''),
    UNIQUE (id, tenant_id)
);
CREATE UNIQUE INDEX sites_name_key ON sites (tenant_id, lower(name));

CREATE TABLE departments (
    id        uuid PRIMARY KEY DEFAULT uuidv7(),
    tenant_id uuid NOT NULL DEFAULT current_setting('app.tenant_id')::uuid REFERENCES tenants (id),
    name      text NOT NULL,
    CONSTRAINT departments_name_is_not_blank CHECK (btrim(name) <> ''),
    UNIQUE (id, tenant_id)
);
CREATE UNIQUE INDEX departments_name_key ON departments (tenant_id, lower(name));

CREATE TABLE service_accounts (
    id            uuid PRIMARY KEY DEFAULT uuidv7(),
    tenant_id     uuid NOT NULL DEFAULT current_setting('app.tenant_id')::uuid REFERENCES tenants (id),
    name          text NOT NULL,
    site_id       uuid,
    department_id uuid,
    is_default    boolean NOT NULL DEFAULT false,
    CONSTRAINT service_accounts_name_is_not_blank CHECK (btrim(name) <> ''),
    UNIQUE (id, tenant_id),
    FOREIGN KEY (site_id, tenant_id) REFERENCES sites (id, tenant_id),
    FOREIGN KEY (department_id, tenant_id) REFERENCES departments (id, tenant_id)
);
CREATE UNIQUE INDEX service_accounts_name_key ON service_accounts (tenant_id, lower(name));
CREATE UNIQUE INDEX service_accounts_place_key ON service_accounts (tenant_id, site_id, department_id) NULLS NOT DISTINCT;
CREATE UNIQUE INDEX service_accounts_one_default_key ON service_accounts (tenant_id) WHERE is_default;
CREATE INDEX service_accounts_site_id_idx ON service_accounts (site_id, tenant_id);
CREATE INDEX service_accounts_department_id_idx ON service_accounts (department_id, tenant_id);

CREATE TABLE service_account_members (
    service_account_id uuid NOT NULL,
    user_id            uuid NOT NULL,
    tenant_id          uuid NOT NULL DEFAULT current_setting('app.tenant_id')::uuid REFERENCES tenants (id),
    PRIMARY KEY (service_account_id, user_id),
    FOREIGN KEY (service_account_id, tenant_id) REFERENCES service_accounts (id, tenant_id) ON DELETE CASCADE,
    FOREIGN KEY (user_id, tenant_id) REFERENCES users (id, tenant_id) ON DELETE CASCADE
);
CREATE INDEX service_account_members_service_account_id_idx ON service_account_members (service_account_id, tenant_id);
CREATE INDEX service_account_members_user_id_idx ON service_account_members (user_id, tenant_id);

DO $$
DECLARE
    tenant_table text;
BEGIN
    FOREACH tenant_table IN ARRAY ARRAY['sites', 'departments', 'service_accounts', 'service_account_members']
    LOOP
        EXECUTE format('CREATE INDEX %I ON %I (tenant_id)', tenant_table || '_tenant_id_idx', tenant_table);
        EXECUTE format('ALTER TABLE %I ENABLE ROW LEVEL SECURITY', tenant_table);
        EXECUTE format('ALTER TABLE %I FORCE ROW LEVEL SECURITY', tenant_table);
        EXECUTE format(
            'CREATE POLICY tenant_isolation ON %I USING (tenant_id = current_setting(''app.tenant_id'')::uuid)'
            ' WITH CHECK (tenant_id = current_setting(''app.tenant_id'')::uuid)',
            tenant_table);
    END LOOP;
END
$$;

INSERT INTO service_accounts (tenant_id, name, is_default)
SELECT id, '既定', true FROM tenants;

INSERT INTO service_account_members (service_account_id, user_id, tenant_id)
SELECT s.id, u.id, u.tenant_id
FROM users u
JOIN service_accounts s ON s.tenant_id = u.tenant_id AND s.is_default;

CREATE FUNCTION new_tenants_start_with_a_default_service_account() RETURNS trigger
LANGUAGE plpgsql AS $$
DECLARE
    previous text := current_setting('app.tenant_id', true);
BEGIN
    PERFORM set_config('app.tenant_id', NEW.id::text, true);
    INSERT INTO service_accounts (tenant_id, name, is_default) VALUES (NEW.id, '既定', true);
    PERFORM set_config('app.tenant_id', coalesce(previous, ''), true);
    RETURN NEW;
END
$$;

CREATE TRIGGER tenants_start_with_a_default_service_account
AFTER INSERT ON tenants
FOR EACH ROW EXECUTE FUNCTION new_tenants_start_with_a_default_service_account();

CREATE FUNCTION new_users_join_the_default_service_account() RETURNS trigger
LANGUAGE plpgsql AS $$
BEGIN
    INSERT INTO service_account_members (service_account_id, user_id, tenant_id)
    SELECT s.id, NEW.id, NEW.tenant_id
    FROM service_accounts s
    WHERE s.tenant_id = NEW.tenant_id AND s.is_default;
    RETURN NEW;
END
$$;

CREATE TRIGGER users_join_the_default_service_account
AFTER INSERT ON users
FOR EACH ROW EXECUTE FUNCTION new_users_join_the_default_service_account();

CREATE FUNCTION service_account_is_visible(service_account uuid) RETURNS boolean
LANGUAGE sql STABLE AS $$
    SELECT CASE coalesce(current_setting('app.service_accounts', true), '')
        WHEN 'all' THEN true
        WHEN '' THEN false
        ELSE service_account = ANY (string_to_array(current_setting('app.service_accounts', true), ',')::uuid[])
    END
$$;

DO $$
DECLARE
    owned text;
BEGIN
    FOREACH owned IN ARRAY ARRAY['service_requests', 'assets', 'organizations', 'alerts']
    LOOP
        EXECUTE format('ALTER TABLE %I ADD COLUMN service_account_id uuid', owned);
        EXECUTE format(
            'UPDATE %I o SET service_account_id = s.id FROM service_accounts s WHERE s.tenant_id = o.tenant_id AND s.is_default',
            owned);
        EXECUTE format('ALTER TABLE %I ALTER COLUMN service_account_id SET NOT NULL', owned);
        EXECUTE format(
            'ALTER TABLE %I ADD CONSTRAINT %I FOREIGN KEY (service_account_id, tenant_id) REFERENCES service_accounts (id, tenant_id)',
            owned, owned || '_service_account_id_fkey');
        EXECUTE format('CREATE INDEX %I ON %I (service_account_id, tenant_id)', owned || '_service_account_id_idx', owned);
        EXECUTE format(
            'CREATE POLICY service_account_visibility ON %I AS RESTRICTIVE'
            ' USING (service_account_is_visible(service_account_id)) WITH CHECK (service_account_is_visible(service_account_id))',
            owned);
    END LOOP;
END
$$;

DROP INDEX organizations_name_key;
CREATE UNIQUE INDEX organizations_name_key ON organizations (tenant_id, service_account_id, lower(name));

CREATE FUNCTION request_is_visible(request uuid) RETURNS boolean
LANGUAGE sql STABLE AS $$
    SELECT EXISTS (SELECT 1 FROM service_requests r WHERE r.id = request)
$$;

CREATE FUNCTION asset_is_visible(asset uuid) RETURNS boolean
LANGUAGE sql STABLE AS $$
    SELECT EXISTS (SELECT 1 FROM assets a WHERE a.id = asset)
$$;

CREATE FUNCTION organization_is_visible(organization uuid) RETURNS boolean
LANGUAGE sql STABLE AS $$
    SELECT EXISTS (SELECT 1 FROM organizations o WHERE o.id = organization)
$$;

CREATE FUNCTION alert_is_visible(alert uuid) RETURNS boolean
LANGUAGE sql STABLE AS $$
    SELECT EXISTS (SELECT 1 FROM alerts a WHERE a.id = alert)
$$;

CREATE FUNCTION activity_is_visible(activity uuid) RETURNS boolean
LANGUAGE sql STABLE AS $$
    SELECT EXISTS (SELECT 1 FROM request_activity a WHERE a.id = activity)
$$;

CREATE FUNCTION approval_is_visible(approval uuid) RETURNS boolean
LANGUAGE sql STABLE AS $$
    SELECT EXISTS (SELECT 1 FROM request_approvals a WHERE a.id = approval)
$$;

DO $$
DECLARE
    follower record;
BEGIN
    FOR follower IN
        SELECT * FROM (VALUES
            ('request_activity', 'request_is_visible(request_id)'),
            ('activity_mentions', 'activity_is_visible(activity_id)'),
            ('attachments', '(request_id IS NULL OR request_is_visible(request_id)) AND (activity_id IS NULL OR activity_is_visible(activity_id))'),
            ('request_participants', 'request_is_visible(request_id)'),
            ('request_labels', 'request_is_visible(request_id)'),
            ('request_links', 'request_is_visible(from_id) AND request_is_visible(to_id)'),
            ('staff_field_values', 'request_is_visible(request_id)'),
            ('work_logs', 'request_is_visible(request_id)'),
            ('satisfaction_ratings', 'request_is_visible(request_id)'),
            ('major_incidents', 'request_is_visible(request_id)'),
            ('problem_records', 'request_is_visible(request_id) AND (fix_change_id IS NULL OR request_is_visible(fix_change_id))'),
            ('change_records', 'request_is_visible(request_id)'),
            ('request_approvals', 'request_is_visible(request_id)'),
            ('request_approval_approvers', 'approval_is_visible(approval_id)'),
            ('request_assets', 'request_is_visible(request_id) AND asset_is_visible(asset_id)'),
            ('request_services', 'request_is_visible(request_id)'),
            ('webhook_alerts', 'request_is_visible(request_id)'),
            ('automation_runs', 'request_is_visible(request_id)'),
            ('organization_members', 'organization_is_visible(organization_id)'),
            ('project_portal_organizations', 'organization_is_visible(organization_id)'),
            ('alert_escalations', 'alert_is_visible(alert_id)')
        ) AS f (table_name, condition)
    LOOP
        EXECUTE format(
            'CREATE POLICY service_account_visibility ON %I AS RESTRICTIVE USING (%s) WITH CHECK (%s)',
            follower.table_name, follower.condition, follower.condition);
    END LOOP;
END
$$;

ALTER TABLE audit_entries
    DROP CONSTRAINT audit_entries_action_is_known,
    ADD CONSTRAINT audit_entries_action_is_known CHECK (action IN (
        'USER_INVITED', 'ACCOUNT_CHANGED', 'SIGN_UP_CHANGED',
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
