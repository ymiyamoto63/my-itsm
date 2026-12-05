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
        WHERE c.contype = 'c' AND pg_get_constraintdef(c.oid) LIKE '%PROJECT%'
        GROUP BY c.conrelid, c.conname, c.oid
    LOOP
        EXECUTE format('ALTER TABLE %s DROP CONSTRAINT %I', item.owner, item.name);
        FOR renamed IN SELECT unnest(item.columns) LOOP
            EXECUTE format('UPDATE %s SET %I = replace(%I, ''PROJECT'', ''SUPPORT_DESK'') WHERE %I LIKE ''%%PROJECT%%''',
                           item.owner, renamed, renamed, renamed);
        END LOOP;
        EXECUTE format('ALTER TABLE %s ADD CONSTRAINT %I %s', item.owner, item.name,
                       replace(item.definition, 'PROJECT', 'SUPPORT_DESK'));
    END LOOP;

    FOR item IN
        SELECT table_name AS owner, column_name AS name
        FROM information_schema.columns
        WHERE table_schema = current_schema() AND (column_name LIKE '%project%' OR column_name LIKE '%help_desk%')
    LOOP
        EXECUTE format('ALTER TABLE %I RENAME COLUMN %I TO %I', item.owner, item.name,
                       replace(replace(item.name, 'help_desk', 'support_desk'), 'project', 'support_desk'));
    END LOOP;

    FOR item IN
        SELECT c.conrelid::regclass AS owner, c.conname AS name
        FROM pg_constraint c
        JOIN pg_namespace n ON n.oid = c.connamespace AND n.nspname = current_schema()
        WHERE c.conname LIKE '%project%' OR c.conname LIKE '%help_desk%'
    LOOP
        renamed := replace(replace(replace(item.name, 'service_projects', 'support_desks'), 'help_desk', 'support_desk'),
                           'project', 'support_desk');
        IF length(renamed) > 63 THEN
            renamed := replace(renamed, 'in_same_support_desk', 'in_same_desk');
        END IF;
        EXECUTE format('ALTER TABLE %s RENAME CONSTRAINT %I TO %I', item.owner, item.name, renamed);
    END LOOP;

    FOR item IN
        SELECT indexname AS name
        FROM pg_indexes
        WHERE schemaname = current_schema() AND (indexname LIKE '%project%' OR indexname LIKE '%help_desk%')
    LOOP
        renamed := replace(replace(replace(item.name, 'service_projects', 'support_desks'), 'help_desk', 'support_desk'),
                           'project', 'support_desk');
        IF length(renamed) > 63 THEN
            renamed := replace(renamed, 'in_same_support_desk', 'in_same_desk');
        END IF;
        EXECUTE format('ALTER INDEX %I RENAME TO %I', item.name, renamed);
    END LOOP;

    FOR item IN
        SELECT tablename AS name
        FROM pg_tables
        WHERE schemaname = current_schema() AND tablename LIKE '%project%'
    LOOP
        EXECUTE format('ALTER TABLE %I RENAME TO %I', item.name,
                       replace(replace(item.name, 'service_projects', 'support_desks'), 'project', 'support_desk'));
    END LOOP;
END
$$;
