import { execFileSync } from 'node:child_process'
import { existsSync, readdirSync, readFileSync } from 'node:fs'
import { join } from 'node:path'
import { COMMENTS_MIGRATION } from './db-docs.mjs'
import { MIGRATION_DIRECTORY, versionOf } from './migrations.mjs'

const CATALOG_QUERY = `
WITH tables AS (
    SELECT c.oid, c.relname
    FROM pg_class c
    JOIN pg_namespace n ON n.oid = c.relnamespace
    WHERE n.nspname = 'public' AND c.relkind IN ('r', 'p')
)
SELECT coalesce(json_agg(json_build_object(
    'name', t.relname,
    'comment', obj_description(t.oid, 'pg_class'),
    'columns', (
        SELECT coalesce(json_agg(json_build_object(
            'name', a.attname,
            'type', format_type(a.atttypid, a.atttypmod),
            'notNull', a.attnotnull,
            'default', pg_get_expr(d.adbin, d.adrelid),
            'identity', a.attidentity <> '',
            'generated', a.attgenerated <> '',
            'comment', col_description(a.attrelid, a.attnum)
        ) ORDER BY a.attnum), '[]')
        FROM pg_attribute a
        LEFT JOIN pg_attrdef d ON d.adrelid = a.attrelid AND d.adnum = a.attnum
        WHERE a.attrelid = t.oid AND a.attnum > 0 AND NOT a.attisdropped
    ),
    'constraints', (
        SELECT coalesce(json_agg(json_build_object(
            'name', k.conname,
            'kind', k.contype,
            'columns', (
                SELECT coalesce(json_agg(a.attname ORDER BY u.ordinality), '[]')
                FROM unnest(k.conkey) WITH ORDINALITY u(attnum, ordinality)
                JOIN pg_attribute a ON a.attrelid = k.conrelid AND a.attnum = u.attnum
            ),
            'references', CASE WHEN k.contype = 'f' THEN json_build_object(
                'table', (SELECT relname FROM pg_class WHERE oid = k.confrelid),
                'columns', (
                    SELECT coalesce(json_agg(a.attname ORDER BY u.ordinality), '[]')
                    FROM unnest(k.confkey) WITH ORDINALITY u(attnum, ordinality)
                    JOIN pg_attribute a ON a.attrelid = k.confrelid AND a.attnum = u.attnum
                ),
                'onDelete', k.confdeltype,
                'onUpdate', k.confupdtype
            ) END,
            'definition', pg_get_constraintdef(k.oid)
        ) ORDER BY k.contype, k.conname), '[]')
        FROM pg_constraint k
        WHERE k.conrelid = t.oid AND k.contype IN ('p', 'u', 'f', 'c', 'x')
    ),
    'indexes', (
        SELECT coalesce(json_agg(json_build_object(
            'name', ic.relname,
            'unique', i.indisunique,
            'primary', i.indisprimary,
            'columns', (
                SELECT coalesce(json_agg(a.attname ORDER BY u.ordinality), '[]')
                FROM unnest(i.indkey::int2[]) WITH ORDINALITY u(attnum, ordinality)
                JOIN pg_attribute a ON a.attrelid = i.indrelid AND a.attnum = u.attnum
                WHERE u.ordinality <= i.indnkeyatts
            ),
            'partial', i.indpred IS NOT NULL,
            'expression', i.indexprs IS NOT NULL,
            'constraint', EXISTS (SELECT 1 FROM pg_constraint k WHERE k.conindid = i.indexrelid AND k.conrelid = i.indrelid),
            'definition', pg_get_indexdef(i.indexrelid)
        ) ORDER BY ic.relname), '[]')
        FROM pg_index i
        JOIN pg_class ic ON ic.oid = i.indexrelid
        WHERE i.indrelid = t.oid
    )
) ORDER BY t.relname), '[]')
FROM tables t
`

const TABLE_NAMES_QUERY = `
SELECT coalesce(json_agg(c.relname ORDER BY c.relname), '[]')
FROM pg_class c
JOIN pg_namespace n ON n.oid = c.relnamespace
WHERE n.nspname = 'public' AND c.relkind IN ('r', 'p')
`

export function migrationFiles(root = process.cwd()) {
  const directory = join(root, MIGRATION_DIRECTORY)
  return readdirSync(directory)
    .filter((name) => versionOf(name) !== null)
    .sort((a, b) => versionOf(a) - versionOf(b))
    .map((name) => ({ name, sql: readFileSync(join(directory, name), 'utf8') }))
}

export function commentsMigration(root = process.cwd()) {
  const path = join(root, MIGRATION_DIRECTORY, COMMENTS_MIGRATION)
  return existsSync(path) ? readFileSync(path, 'utf8') : null
}

export function postgresImage(root = process.cwd()) {
  const match = /image:\s*(postgres:\S+)/.exec(readFileSync(join(root, 'compose.yaml'), 'utf8'))
  if (match === null) throw new Error('compose.yaml has no postgres image for the db service')
  return match[1]
}

const docker = (args, input) =>
  execFileSync('docker', args, { encoding: 'utf8', input, stdio: ['pipe', 'pipe', 'pipe'], maxBuffer: 64 * 1024 * 1024 })

const pause = (milliseconds) => Atomics.wait(new Int32Array(new SharedArrayBuffer(4)), 0, 0, milliseconds)

function psql(container, args, input) {
  return docker(['exec', '-i', container, 'psql', '-h', '127.0.0.1', '-U', 'postgres', '-X', '-q', '-v', 'ON_ERROR_STOP=1', ...args], input)
}

function waitUntilReady(container) {
  for (let attempt = 0; attempt < 120; attempt++) {
    try {
      psql(container, ['-c', 'SELECT 1'])
      return
    } catch {
      pause(500)
    }
  }
  throw new Error('PostgreSQL did not start within 60 seconds')
}

export function recordCreations(createdBy, presentTables, migration) {
  for (const table of Object.keys(createdBy)) {
    if (!presentTables.includes(table)) delete createdBy[table]
  }
  for (const table of presentTables) {
    createdBy[table] ??= migration
  }
}

export function readSchema(root = process.cwd()) {
  const migrations = migrationFiles(root)
  let container
  try {
    container = docker(['run', '--detach', '--rm', '--env', 'POSTGRES_HOST_AUTH_METHOD=trust', postgresImage(root)]).trim()
  } catch (error) {
    throw new Error(`The DB design needs Docker to apply the migrations to a throwaway PostgreSQL: ${error.message}`)
  }
  try {
    waitUntilReady(container)
    const createdBy = {}
    for (const migration of migrations) {
      try {
        psql(container, ['--single-transaction', '-f', '-'], migration.sql)
      } catch (error) {
        throw new Error(`${migration.name} failed to apply: ${error.stderr || error.message}`)
      }
      recordCreations(createdBy, JSON.parse(psql(container, ['-At', '-c', TABLE_NAMES_QUERY])), migration.name)
    }
    const comments = commentsMigration(root)
    if (comments !== null) {
      try {
        psql(container, ['--single-transaction', '-f', '-'], comments)
      } catch (error) {
        throw new Error(`${COMMENTS_MIGRATION} failed to apply: ${error.stderr || error.message}`)
      }
    }
    const tables = JSON.parse(psql(container, ['-At', '-c', CATALOG_QUERY]))
    return {
      migration: migrations.at(-1)?.name ?? null,
      tables: tables.map((table) => ({ ...table, createdBy: createdBy[table.name] ?? null })),
    }
  } finally {
    docker(['rm', '--force', container])
  }
}
