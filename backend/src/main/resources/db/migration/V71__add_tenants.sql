CREATE TABLE tenants (
    id   uuid PRIMARY KEY DEFAULT uuidv7(),
    slug text NOT NULL UNIQUE,
    CONSTRAINT tenants_slug_is_valid CHECK (slug ~ '^[a-z0-9]([a-z0-9-]{0,30}[a-z0-9])?$')
);

INSERT INTO tenants (id, slug) VALUES ('00000000-0000-0000-0000-000000000001', 'default');

ALTER TABLE site_settings DROP CONSTRAINT site_settings_has_one_row;
ALTER TABLE site_settings DROP CONSTRAINT site_settings_pkey;
ALTER TABLE site_settings DROP COLUMN id;

DROP INDEX users_email_key;
DROP INDEX service_projects_key_key;
DROP INDEX organizations_name_key;
DROP INDEX services_name_key;
DROP INDEX asset_types_name_key;

DO $$
DECLARE
    tenant_table record;
    foreign_key record;
    columns text;
    referenced text;
    on_delete text;
BEGIN
    FOR tenant_table IN
        SELECT c.relname
        FROM pg_class c
        JOIN pg_namespace n ON n.oid = c.relnamespace
        WHERE n.nspname = 'public' AND c.relkind = 'r'
          AND c.relname NOT IN ('tenants', 'flyway_schema_history')
    LOOP
        EXECUTE format(
            'ALTER TABLE %I ADD COLUMN tenant_id uuid NOT NULL DEFAULT %L',
            tenant_table.relname, '00000000-0000-0000-0000-000000000001');
        EXECUTE format(
            'ALTER TABLE %I ALTER COLUMN tenant_id SET DEFAULT current_setting(''app.tenant_id'')::uuid',
            tenant_table.relname);
    END LOOP;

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
    WHERE k.contype = 'f' AND n.nspname = 'public';

    FOR foreign_key IN SELECT * FROM tenant_foreign_keys ORDER BY table_name, conname LOOP
        IF NOT EXISTS (
            SELECT 1
            FROM pg_index i
            WHERE i.indrelid = foreign_key.referenced_table::regclass
              AND i.indisunique AND i.indpred IS NULL AND i.indexprs IS NULL
              AND ARRAY(SELECT a.attname::text FROM pg_attribute a
                        WHERE a.attrelid = i.indrelid AND a.attnum = ANY(i.indkey)
                        ORDER BY a.attname)
                  = ARRAY(SELECT unnest(foreign_key.referenced_columns || 'tenant_id'::text) ORDER BY 1)
        ) THEN
            EXECUTE format('ALTER TABLE %I ADD UNIQUE (%s)',
                foreign_key.referenced_table,
                (SELECT string_agg(quote_ident(c), ', ') FROM unnest(foreign_key.referenced_columns || 'tenant_id'::text) c));
        END IF;

        columns := (SELECT string_agg(quote_ident(c), ', ') FROM unnest(foreign_key.columns || 'tenant_id'::text) c);
        referenced := (SELECT string_agg(quote_ident(c), ', ')
                       FROM unnest(foreign_key.referenced_columns || 'tenant_id'::text) c);
        on_delete := CASE foreign_key.confdeltype
            WHEN 'c' THEN 'CASCADE'
            WHEN 'r' THEN 'RESTRICT'
            WHEN 'n' THEN format('SET NULL (%s)', (SELECT string_agg(quote_ident(c), ', ')
                                                   FROM unnest(coalesce(foreign_key.set_null_columns, foreign_key.columns)) c))
            WHEN 'd' THEN format('SET DEFAULT (%s)', (SELECT string_agg(quote_ident(c), ', ')
                                                      FROM unnest(coalesce(foreign_key.set_null_columns, foreign_key.columns)) c))
            ELSE 'NO ACTION'
        END;
        EXECUTE format('ALTER TABLE %I DROP CONSTRAINT %I', foreign_key.table_name, foreign_key.conname);
        EXECUTE format('ALTER TABLE %I ADD CONSTRAINT %I FOREIGN KEY (%s) REFERENCES %I (%s) ON DELETE %s%s',
            foreign_key.table_name, foreign_key.conname, columns, foreign_key.referenced_table, referenced, on_delete,
            CASE WHEN foreign_key.condeferrable
                 THEN CASE WHEN foreign_key.condeferred THEN ' DEFERRABLE INITIALLY DEFERRED' ELSE ' DEFERRABLE' END
                 ELSE '' END);
    END LOOP;

    FOR foreign_key IN SELECT * FROM tenant_foreign_keys ORDER BY table_name, conname LOOP
        IF NOT EXISTS (
            SELECT 1
            FROM pg_index i
            WHERE i.indrelid = foreign_key.table_name::regclass
              AND ARRAY(SELECT a.attname::text
                        FROM unnest((string_to_array(i.indkey::text, ' ')::int2[])[1:cardinality(foreign_key.columns) + 1]) k(attnum)
                        JOIN pg_attribute a ON a.attrelid = i.indrelid AND a.attnum = k.attnum
                        ORDER BY 1)
                  = ARRAY(SELECT unnest(foreign_key.columns || 'tenant_id'::text) ORDER BY 1)
        ) THEN
            EXECUTE format('CREATE INDEX %I ON %I (%s)',
                left(regexp_replace(foreign_key.conname, '_fkey$', ''), 53) || '_tenant_idx',
                foreign_key.table_name,
                (SELECT string_agg(quote_ident(c), ', ') FROM unnest(foreign_key.columns || 'tenant_id'::text) c));
        END IF;
    END LOOP;

    FOR foreign_key IN
        SELECT DISTINCT ic.relname AS index_name
        FROM tenant_foreign_keys f
        JOIN pg_index i ON i.indrelid = f.table_name::regclass
        JOIN pg_class ic ON ic.oid = i.indexrelid
        WHERE NOT i.indisunique
          AND NOT EXISTS (SELECT 1 FROM pg_constraint k WHERE k.conindid = i.indexrelid)
          AND i.indpred IS NULL AND i.indexprs IS NULL
          AND ARRAY(SELECT a.attname::text
                    FROM unnest(string_to_array(i.indkey::text, ' ')::int2[]) WITH ORDINALITY k(attnum, ordinality)
                    JOIN pg_attribute a ON a.attrelid = i.indrelid AND a.attnum = k.attnum
                    ORDER BY k.ordinality) = f.columns
    LOOP
        EXECUTE format('DROP INDEX %I', foreign_key.index_name);
    END LOOP;

    FOR tenant_table IN
        SELECT c.relname
        FROM pg_class c
        JOIN pg_namespace n ON n.oid = c.relnamespace
        WHERE n.nspname = 'public' AND c.relkind = 'r'
          AND c.relname NOT IN ('tenants', 'flyway_schema_history')
    LOOP
        EXECUTE format('ALTER TABLE %I ADD CONSTRAINT %I FOREIGN KEY (tenant_id) REFERENCES tenants (id)',
            tenant_table.relname, tenant_table.relname || '_tenant_id_fkey');
        IF NOT EXISTS (
            SELECT 1
            FROM pg_index i
            JOIN pg_attribute a ON a.attrelid = i.indrelid AND a.attnum = i.indkey[0]
            WHERE i.indrelid = tenant_table.relname::regclass AND a.attname = 'tenant_id'
        ) THEN
            EXECUTE format('CREATE INDEX %I ON %I (tenant_id)', tenant_table.relname || '_tenant_id_idx', tenant_table.relname);
        END IF;
        EXECUTE format('ALTER TABLE %I ENABLE ROW LEVEL SECURITY', tenant_table.relname);
        EXECUTE format('ALTER TABLE %I FORCE ROW LEVEL SECURITY', tenant_table.relname);
        EXECUTE format(
            'CREATE POLICY tenant_isolation ON %I USING (tenant_id = current_setting(''app.tenant_id'')::uuid)'
            ' WITH CHECK (tenant_id = current_setting(''app.tenant_id'')::uuid)',
            tenant_table.relname);
    END LOOP;
END
$$;

ALTER TABLE site_settings ADD PRIMARY KEY (tenant_id);

ALTER TABLE received_mails DROP CONSTRAINT received_mails_pkey, ADD PRIMARY KEY (tenant_id, message_id);

CREATE UNIQUE INDEX users_email_key ON users (tenant_id, email);
CREATE UNIQUE INDEX service_projects_key_key ON service_projects (tenant_id, key);
CREATE UNIQUE INDEX organizations_name_key ON organizations (tenant_id, lower(name));
CREATE UNIQUE INDEX services_name_key ON services (tenant_id, lower(name));
CREATE UNIQUE INDEX asset_types_name_key ON asset_types (tenant_id, lower(name));
