DO $$
DECLARE
    granted record;
BEGIN
    IF '${appDatabaseUser}' = current_user THEN
        RAISE EXCEPTION 'the application must not connect as the owner of the tables';
    END IF;
    IF NOT EXISTS (SELECT 1 FROM pg_roles WHERE rolname = '${appDatabaseUser}') THEN
        EXECUTE format('CREATE ROLE %I LOGIN', '${appDatabaseUser}');
    END IF;
    EXECUTE format(
        'ALTER ROLE %I WITH LOGIN NOSUPERUSER NOCREATEDB NOCREATEROLE NOREPLICATION NOBYPASSRLS PASSWORD %L',
        '${appDatabaseUser}', '${appDatabasePassword}');
    FOR granted IN
        SELECT g.rolname
        FROM pg_auth_members m
        JOIN pg_roles g ON g.oid = m.roleid
        JOIN pg_roles u ON u.oid = m.member
        WHERE u.rolname = '${appDatabaseUser}'
    LOOP
        EXECUTE format('REVOKE %I FROM %I', granted.rolname, '${appDatabaseUser}');
    END LOOP;
    IF EXISTS (SELECT 1 FROM pg_class c JOIN pg_namespace n ON n.oid = c.relnamespace
               WHERE n.nspname = 'public' AND pg_has_role('${appDatabaseUser}', c.relowner, 'MEMBER')) THEN
        RAISE EXCEPTION 'the application must not connect as the owner of the tables';
    END IF;
    EXECUTE format('GRANT USAGE ON SCHEMA public TO %I', '${appDatabaseUser}');
    EXECUTE format('GRANT SELECT, INSERT, UPDATE, DELETE ON ALL TABLES IN SCHEMA public TO %I', '${appDatabaseUser}');
    EXECUTE format('REVOKE INSERT, UPDATE, DELETE ON tenants FROM %I', '${appDatabaseUser}');
    EXECUTE format('GRANT EXECUTE ON FUNCTION create_tenant(text, text), rename_current_tenant(text), set_tenant_status(uuid, text), delete_tenant(uuid) TO %I', '${appDatabaseUser}');
    EXECUTE format('REVOKE ALL ON ${flyway:table} FROM %I', '${appDatabaseUser}');
    EXECUTE format('GRANT USAGE, SELECT ON ALL SEQUENCES IN SCHEMA public TO %I', '${appDatabaseUser}');
    EXECUTE format(
        'ALTER DEFAULT PRIVILEGES IN SCHEMA public GRANT SELECT, INSERT, UPDATE, DELETE ON TABLES TO %I',
        '${appDatabaseUser}');
    EXECUTE format('ALTER DEFAULT PRIVILEGES IN SCHEMA public GRANT USAGE, SELECT ON SEQUENCES TO %I', '${appDatabaseUser}');
END
$$;
