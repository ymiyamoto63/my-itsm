DO $$
DECLARE
    kept uuid;
    removed record;
BEGIN
    SELECT id INTO kept FROM tenants ORDER BY created_at, id LIMIT 1;
    FOR removed IN SELECT id FROM tenants WHERE id <> kept LOOP
        UPDATE tenants SET status = 'SUSPENDED' WHERE id = removed.id;
        PERFORM delete_tenant(removed.id);
    END LOOP;
END
$$;

CREATE TABLE branding (
    id   boolean PRIMARY KEY DEFAULT true,
    name text NOT NULL,
    CONSTRAINT branding_has_one_row CHECK (id),
    CONSTRAINT branding_name_is_not_blank CHECK (btrim(name) <> '')
);
INSERT INTO branding (name)
SELECT coalesce((SELECT name FROM tenants ORDER BY created_at, id LIMIT 1), 'サービスデスク');

CREATE TABLE logos (
    id         boolean PRIMARY KEY DEFAULT true,
    image      bytea NOT NULL,
    updated_at timestamptz NOT NULL DEFAULT now(),
    CONSTRAINT logos_has_one_row CHECK (id)
);

DROP TRIGGER tenants_start_with_a_default_service_account ON tenants;
DROP FUNCTION new_tenants_start_with_a_default_service_account();
DROP FUNCTION create_tenant(text, text);
DROP FUNCTION set_tenant_status(uuid, text);
DROP FUNCTION rename_current_tenant(text);
DROP FUNCTION delete_tenant(uuid);
DROP TABLE operators;

DO $$
DECLARE
    separated record;
BEGIN
    FOR separated IN
        SELECT c.relname FROM pg_policy p JOIN pg_class c ON c.oid = p.polrelid
        WHERE p.polname = 'service_account_visibility'
    LOOP
        EXECUTE format('DROP POLICY service_account_visibility ON %I', separated.relname);
    END LOOP;
END
$$;
DROP TRIGGER users_join_the_default_service_account ON users;
DROP FUNCTION new_users_join_the_default_service_account();
DROP FUNCTION activity_is_visible(uuid);
DROP FUNCTION approval_is_visible(uuid);
DROP FUNCTION alert_is_visible(uuid);
DROP FUNCTION organization_is_visible(uuid);
DROP FUNCTION asset_is_visible(uuid);
DROP FUNCTION request_is_visible(uuid);
DROP FUNCTION service_account_is_visible(uuid);

UPDATE organizations o
SET name = o.name || ' (' || s.name || ')'
FROM (SELECT id, row_number() OVER (PARTITION BY lower(name) ORDER BY id) AS position FROM organizations) d,
     service_accounts s
WHERE d.id = o.id AND d.position > 1 AND s.id = o.service_account_id;
UPDATE assets a
SET name = a.name || ' (' || s.name || ')'
FROM (SELECT id, row_number() OVER (PARTITION BY type_id, lower(name) ORDER BY id) AS position FROM assets) d,
     service_accounts s
WHERE d.id = a.id AND d.position > 1 AND s.id = a.service_account_id;
DROP INDEX organizations_name_key;
DROP INDEX assets_type_name_key;
ALTER TABLE service_requests DROP COLUMN service_account_id;
ALTER TABLE assets DROP COLUMN service_account_id;
ALTER TABLE organizations DROP COLUMN service_account_id;
ALTER TABLE alerts DROP COLUMN service_account_id;
ALTER TABLE alert_integrations DROP COLUMN target_service_account_id;
DROP TABLE service_account_members;
DROP TABLE service_accounts;
DROP TABLE sites;
DROP TABLE departments;

DO $$
DECLARE
    foreign_key record;
    kept_columns text[];
    kept_referenced text[];
    on_delete text;
BEGIN
    CREATE TEMPORARY TABLE tenant_foreign_keys ON COMMIT DROP AS
    SELECT k.conname,
           k.conrelid::regclass::text AS table_name,
           k.confrelid::regclass::text AS referenced_table,
           (SELECT array_agg(a.attname::text ORDER BY u.ordinality)
            FROM unnest(k.conkey) WITH ORDINALITY u(attnum, ordinality)
            JOIN pg_attribute a ON a.attrelid = k.conrelid AND a.attnum = u.attnum) AS columns,
           (SELECT array_agg(a.attname::text ORDER BY u.ordinality)
            FROM unnest(k.confkey) WITH ORDINALITY u(attnum, ordinality)
            JOIN pg_attribute a ON a.attrelid = k.confrelid AND a.attnum = u.attnum) AS referenced_columns,
           (SELECT array_agg(a.attname::text ORDER BY u.ordinality)
            FROM unnest(k.confdelsetcols) WITH ORDINALITY u(attnum, ordinality)
            JOIN pg_attribute a ON a.attrelid = k.conrelid AND a.attnum = u.attnum) AS set_null_columns,
           k.confdeltype,
           k.condeferrable,
           k.condeferred
    FROM pg_constraint k
    JOIN pg_namespace n ON n.oid = k.connamespace
    WHERE k.contype = 'f' AND n.nspname = 'public' AND k.confrelid <> 'tenants'::regclass;

    FOR foreign_key IN SELECT * FROM tenant_foreign_keys ORDER BY table_name, conname LOOP
        kept_columns := array_remove(foreign_key.columns, 'tenant_id');
        kept_referenced := array_remove(foreign_key.referenced_columns, 'tenant_id');
        CONTINUE WHEN cardinality(kept_columns) = cardinality(foreign_key.columns);

        IF NOT EXISTS (
            SELECT 1
            FROM pg_index i
            WHERE i.indrelid = foreign_key.referenced_table::regclass
              AND i.indisunique AND i.indpred IS NULL AND i.indexprs IS NULL
              AND ARRAY(SELECT a.attname::text FROM pg_attribute a
                        WHERE a.attrelid = i.indrelid AND a.attnum = ANY(i.indkey)
                        ORDER BY a.attname)
                  = ARRAY(SELECT unnest(kept_referenced) ORDER BY 1)
        ) THEN
            EXECUTE format('ALTER TABLE %I ADD UNIQUE (%s)',
                foreign_key.referenced_table,
                (SELECT string_agg(quote_ident(c), ', ') FROM unnest(kept_referenced) c));
        END IF;

        on_delete := CASE foreign_key.confdeltype
            WHEN 'c' THEN 'CASCADE'
            WHEN 'r' THEN 'RESTRICT'
            WHEN 'n' THEN format('SET NULL (%s)', (SELECT string_agg(quote_ident(c), ', ')
                                                   FROM unnest(coalesce(foreign_key.set_null_columns, kept_columns)) c))
            WHEN 'd' THEN format('SET DEFAULT (%s)', (SELECT string_agg(quote_ident(c), ', ')
                                                      FROM unnest(coalesce(foreign_key.set_null_columns, kept_columns)) c))
            ELSE 'NO ACTION'
        END;
        EXECUTE format('ALTER TABLE %I DROP CONSTRAINT %I', foreign_key.table_name, foreign_key.conname);
        EXECUTE format('ALTER TABLE %I ADD CONSTRAINT %I FOREIGN KEY (%s) REFERENCES %I (%s) ON DELETE %s%s',
            foreign_key.table_name, regexp_replace(foreign_key.conname, '_tenant_id_fkey$', '_fkey'),
            (SELECT string_agg(quote_ident(c), ', ') FROM unnest(kept_columns) c),
            foreign_key.referenced_table,
            (SELECT string_agg(quote_ident(c), ', ') FROM unnest(kept_referenced) c),
            on_delete,
            CASE WHEN foreign_key.condeferrable
                 THEN CASE WHEN foreign_key.condeferred THEN ' DEFERRABLE INITIALLY DEFERRED' ELSE ' DEFERRABLE' END
                 ELSE '' END);
    END LOOP;
END
$$;

DROP INDEX users_email_key;
CREATE UNIQUE INDEX users_email_key ON users (email);
DROP INDEX service_projects_key_key;
CREATE UNIQUE INDEX service_projects_key_key ON service_projects (key);
CREATE UNIQUE INDEX organizations_name_key ON organizations (lower(name));
CREATE UNIQUE INDEX assets_type_name_key ON assets (type_id, lower(name));
DROP INDEX services_name_key;
CREATE UNIQUE INDEX services_name_key ON services (lower(name));
DROP INDEX asset_types_name_key;
CREATE UNIQUE INDEX asset_types_name_key ON asset_types (lower(name));
DROP INDEX project_email_channels_address_key;
CREATE UNIQUE INDEX project_email_channels_address_key ON project_email_channels (address);
ALTER TABLE received_mails DROP CONSTRAINT received_mails_pkey, ADD PRIMARY KEY (message_id);
ALTER TABLE sign_up_settings DROP CONSTRAINT sign_up_settings_pkey;
ALTER TABLE sign_up_settings ADD COLUMN id boolean NOT NULL DEFAULT true;
ALTER TABLE sign_up_settings ADD PRIMARY KEY (id);
ALTER TABLE sign_up_settings ADD CONSTRAINT sign_up_settings_has_one_row CHECK (id);

DO $$
DECLARE
    leftover text;
    tenant_table text;
BEGIN
    FOR leftover IN
        SELECT pg_get_indexdef(i.indexrelid)
        FROM pg_index i
        JOIN pg_class c ON c.oid = i.indrelid
        JOIN pg_namespace n ON n.oid = c.relnamespace
        WHERE n.nspname = 'public' AND i.indisunique AND c.relname <> 'tenant_logos'
          AND EXISTS (SELECT 1 FROM pg_attribute a
                      WHERE a.attrelid = i.indrelid AND a.attnum = ANY(i.indkey) AND a.attname = 'tenant_id')
          AND NOT (i.indnatts = 2 AND EXISTS (
              SELECT 1 FROM pg_index p
              WHERE p.indrelid = i.indrelid AND p.indisprimary AND p.indnatts = 1 AND p.indkey[0] = ANY(i.indkey)))
          AND NOT EXISTS (
              SELECT 1 FROM pg_index o
              WHERE o.indrelid = i.indrelid AND o.indisunique AND o.indexrelid <> i.indexrelid
                AND o.indpred IS NULL AND o.indexprs IS NULL
                AND NOT EXISTS (SELECT 1 FROM pg_attribute a
                                WHERE a.attrelid = o.indrelid AND a.attnum = ANY(o.indkey) AND a.attname = 'tenant_id')
                AND ARRAY(SELECT x FROM unnest(o.indkey::int2[]) x ORDER BY 1)
                    = ARRAY(SELECT x FROM unnest(i.indkey::int2[]) x
                            WHERE x <> (SELECT a.attnum FROM pg_attribute a
                                        WHERE a.attrelid = i.indrelid AND a.attname = 'tenant_id')
                            ORDER BY 1))
    LOOP
        RAISE EXCEPTION 'a unique key would be lost with tenant_id: %', leftover;
    END LOOP;

    FOR tenant_table IN
        SELECT c.relname
        FROM pg_class c
        JOIN pg_namespace n ON n.oid = c.relnamespace
        JOIN pg_attribute a ON a.attrelid = c.oid AND a.attname = 'tenant_id' AND NOT a.attisdropped
        WHERE n.nspname = 'public' AND c.relkind = 'r'
    LOOP
        EXECUTE format('DROP POLICY IF EXISTS tenant_isolation ON %I', tenant_table);
        EXECUTE format('ALTER TABLE %I DROP COLUMN tenant_id CASCADE', tenant_table);
    END LOOP;

    FOR tenant_table IN
        SELECT c.relname
        FROM pg_class c
        JOIN pg_namespace n ON n.oid = c.relnamespace
        WHERE n.nspname = 'public' AND c.relkind = 'r' AND c.relrowsecurity
          AND NOT EXISTS (SELECT 1 FROM pg_policy p WHERE p.polrelid = c.oid)
    LOOP
        EXECUTE format('ALTER TABLE %I NO FORCE ROW LEVEL SECURITY', tenant_table);
        EXECUTE format('ALTER TABLE %I DISABLE ROW LEVEL SECURITY', tenant_table);
    END LOOP;
END
$$;

DO $$
DECLARE
    foreign_key record;
BEGIN
    FOR foreign_key IN
        SELECT k.conname, k.conrelid::regclass::text AS table_name,
               (SELECT string_agg(quote_ident(a.attname), ', ' ORDER BY u.ordinality)
                FROM unnest(k.conkey) WITH ORDINALITY u(attnum, ordinality)
                JOIN pg_attribute a ON a.attrelid = k.conrelid AND a.attnum = u.attnum) AS columns
        FROM pg_constraint k
        JOIN pg_namespace n ON n.oid = k.connamespace
        WHERE k.contype = 'f' AND n.nspname = 'public'
          AND NOT EXISTS (
              SELECT 1
              FROM pg_index i
              WHERE i.indrelid = k.conrelid
                AND (string_to_array(i.indkey::text, ' ')::int2[])[1:cardinality(k.conkey)] @> k.conkey
                AND (string_to_array(i.indkey::text, ' ')::int2[])[1:cardinality(k.conkey)] <@ k.conkey)
        ORDER BY 2, 1
    LOOP
        EXECUTE format('CREATE INDEX %I ON %I (%s)',
            left(regexp_replace(foreign_key.conname, '_fkey$', ''), 59) || '_idx',
            foreign_key.table_name, foreign_key.columns);
    END LOOP;
END
$$;

INSERT INTO logos (image, updated_at) SELECT image, updated_at FROM tenant_logos;
DROP TABLE tenant_logos;
DROP TABLE tenants;

DELETE FROM audit_entries
WHERE action IN ('TENANT_EXPORTED', 'SERVICE_ACCOUNT_CREATED', 'SERVICE_ACCOUNT_CHANGED', 'SERVICE_ACCOUNT_DELETED',
                 'SERVICE_ACCOUNT_MEMBER_ADDED', 'SERVICE_ACCOUNT_MEMBER_REMOVED', 'SITES_CHANGED', 'DEPARTMENTS_CHANGED');
UPDATE audit_entries SET action = 'SERVICE_DESK_RENAMED' WHERE action = 'TENANT_RENAMED';
UPDATE audit_entries SET action = 'LOGO_CHANGED' WHERE action = 'TENANT_LOGO_CHANGED';
UPDATE audit_entries SET action = 'LOGO_REMOVED' WHERE action = 'TENANT_LOGO_REMOVED';
ALTER TABLE audit_entries
    DROP CONSTRAINT audit_entries_action_is_known,
    ADD CONSTRAINT audit_entries_action_is_known CHECK (action IN (
        'USER_INVITED', 'ACCOUNT_CHANGED', 'SIGN_UP_CHANGED',
        'SERVICE_DESK_RENAMED', 'LOGO_CHANGED', 'LOGO_REMOVED',
        'ORGANIZATION_CREATED', 'ORGANIZATION_RENAMED', 'ORGANIZATION_DELETED',
        'ORGANIZATION_MEMBER_ADDED', 'ORGANIZATION_MEMBER_REMOVED',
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
