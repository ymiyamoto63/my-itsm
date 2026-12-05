DO $$
DECLARE
    item record;
    renamed text;
BEGIN
    FOR item IN
        SELECT c.conrelid::regclass AS owner, c.conname AS name, pg_get_constraintdef(c.oid) AS definition,
               array_agg(a.attname) AS columns
        FROM pg_constraint c
        JOIN pg_namespace n ON n.oid = c.connamespace AND n.nspname = current_schema()
        JOIN pg_attribute a ON a.attrelid = c.conrelid AND a.attnum = ANY (c.conkey)
        WHERE c.contype = 'c' AND pg_get_constraintdef(c.oid) LIKE '%SUPPORT_DESK%'
        GROUP BY c.conrelid, c.conname, c.oid
    LOOP
        EXECUTE format('ALTER TABLE %s DROP CONSTRAINT %I', item.owner, item.name);
        FOR renamed IN SELECT unnest(item.columns) LOOP
            EXECUTE format('UPDATE %s SET %I = replace(%I, ''SUPPORT_DESK'', ''SERVICE'') WHERE %I LIKE ''%%SUPPORT_DESK%%''',
                           item.owner, renamed, renamed, renamed);
        END LOOP;
        EXECUTE format('ALTER TABLE %s ADD CONSTRAINT %I %s', item.owner, item.name,
                       replace(item.definition, 'SUPPORT_DESK', 'SERVICE'));
    END LOOP;

    UPDATE audit_entries
    SET changes = replace(changes::text, '"supportDesk', '"itService')::jsonb
    WHERE changes::text LIKE '%"supportDesk%';

    FOR item IN
        SELECT table_name AS owner, column_name AS name
        FROM information_schema.columns
        WHERE table_schema = current_schema() AND column_name LIKE '%support_desk%'
          AND table_name IN (SELECT tablename FROM pg_tables WHERE schemaname = current_schema())
    LOOP
        EXECUTE format('ALTER TABLE %I RENAME COLUMN %I TO %I', item.owner, item.name,
                       replace(item.name, 'support_desk', 'service'));
    END LOOP;

    FOR item IN
        SELECT c.conrelid::regclass AS owner, c.conname AS name
        FROM pg_constraint c
        JOIN pg_namespace n ON n.oid = c.connamespace AND n.nspname = current_schema()
        WHERE c.conname LIKE '%support_desk%'
    LOOP
        EXECUTE format('ALTER TABLE %s RENAME CONSTRAINT %I TO %I', item.owner, item.name,
                       replace(item.name, 'support_desk', 'service'));
    END LOOP;

    FOR item IN
        SELECT indexname AS name
        FROM pg_indexes
        WHERE schemaname = current_schema() AND indexname LIKE '%support_desk%'
    LOOP
        EXECUTE format('ALTER INDEX %I RENAME TO %I', item.name, replace(item.name, 'support_desk', 'service'));
    END LOOP;

    FOR item IN
        SELECT tablename AS name
        FROM pg_tables
        WHERE schemaname = current_schema() AND tablename LIKE '%support_desk%'
    LOOP
        EXECUTE format('ALTER TABLE %I RENAME TO %I', item.name, replace(item.name, 'support_desk', 'service'));
    END LOOP;
END
$$;
