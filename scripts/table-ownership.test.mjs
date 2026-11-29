import assert from 'node:assert/strict'
import { test } from 'node:test'
import { createdTables, tableOwnershipProblems } from './table-ownership.mjs'

const ROOT = 'backend/src/main/java/com/example/backend/'
const source = (path, ...lines) => ({ path: `${ROOT}${path}`, text: lines.join('\n') })
const tables = createdTables(['CREATE TABLE users (id uuid);', 'create table if not exists service_requests (id uuid);'])

test('reads the tables that the migrations create', () => {
  assert.deepEqual([...tables].sort(), ['service_requests', 'users'])
})

test('accepts a feature that uses its own tables and the tables of the features it imports', () => {
  const sources = [
    source('identity/infrastructure/JdbcUsers.java', 'INSERT INTO users (id) VALUES (:id)'),
    source('request/infrastructure/JdbcServiceRequests.java', 'import com.example.backend.identity.domain.UserId;', 'insert into service_requests (id) values (:id)', 'SELECT * FROM service_requests r JOIN users u ON u.id = r.reporter_id'),
  ]
  assert.deepEqual(tableOwnershipProblems(sources, tables), [])
})

test('rejects a feature that uses the table of a feature it does not import, once for each table', () => {
  const sources = [
    source('identity/infrastructure/JdbcUsers.java', 'INSERT INTO users (id) VALUES (:id)'),
    source('request/infrastructure/JdbcServiceRequests.java', 'INSERT INTO service_requests (id) VALUES (:id)'),
    source('identity/infrastructure/JdbcUserStats.java', 'SELECT count(*) FROM service_requests', 'UPDATE service_requests SET reporter_id = NULL'),
  ]
  assert.deepEqual(tableOwnershipProblems(sources, tables), [
    `${ROOT}identity/infrastructure/JdbcUserStats.java が機能 request の表 service_requests を使うが、identity は request に依存していない (ArchUnit から見えない依存になる)`,
  ])
})

test('rejects a table that two features add rows to', () => {
  const sources = [
    source('identity/infrastructure/JdbcUsers.java', 'INSERT INTO users (id) VALUES (:id)'),
    source('request/infrastructure/JdbcReporters.java', 'import com.example.backend.identity.domain.UserId;', 'INSERT INTO users (id) VALUES (:id)'),
  ]
  assert.deepEqual(tableOwnershipProblems(sources, tables), ['表 users に複数の機能 (identity, request) が行を足している。持ち主の機能を 1 つにする'])
})

test('ignores words that are not tables and the shared package', () => {
  const sources = [
    source('identity/infrastructure/JdbcUsers.java', 'INSERT INTO users (id) VALUES (:id)', 'SELECT x FROM jsonb_array_elements(:items)'),
    source('shared/infrastructure/Db.java', 'SELECT 1 FROM users'),
  ]
  assert.deepEqual(tableOwnershipProblems(sources, tables), [])
})
