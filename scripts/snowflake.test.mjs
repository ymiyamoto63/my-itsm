import assert from 'node:assert/strict'
import { readdirSync, readFileSync } from 'node:fs'
import { join } from 'node:path'
import { test } from 'node:test'
import { snowflakeProblems } from './snowflake.mjs'

const directory = new URL('../snowflake/setup/', import.meta.url).pathname
const setup = readdirSync(directory)
  .filter((name) => name.endsWith('.sql'))
  .sort()
  .map((name) => ({ path: name, sql: readFileSync(join(directory, name), 'utf8') }))

function changed(path, from, to) {
  return setup.map((file) => {
    if (file.path !== path) return file
    assert.ok(file.sql.includes(from), `${path} has no "${from}"`)
    return { ...file, sql: file.sql.replace(from, to) }
  })
}

test('accepts the setup in the repository', () => {
  assert.deepEqual(snowflakeProblems(setup), [])
})

test('finds a grant that lets the app read the search service or the tables', () => {
  for (const grant of [
    'GRANT USAGE ON CORTEX SEARCH SERVICE ITSM_ASSISTANT.KNOWLEDGE.KNOWLEDGE_SEARCH TO ROLE ASSISTANT_APP;',
    'GRANT USAGE ON SCHEMA ITSM_ASSISTANT.SECURITY TO ROLE ASSISTANT_APP;',
    'GRANT SELECT ON TABLE ITSM_ASSISTANT.KNOWLEDGE.DOCUMENTS TO ROLE ASSISTANT_APP;',
  ]) {
    const files = changed('07_access.sql', 'USE ROLE ACCOUNTADMIN;', `${grant}\nUSE ROLE ACCOUNTADMIN;`)
    assert.match(snowflakeProblems(files).join('\n'), /ASSISTANT_APP may use only/)
  }
})

test('finds a table without the row access policy', () => {
  const files = changed('03_row_access_policies.sql', 'ALTER TABLE KNOWLEDGE.DOCUMENTS ADD ROW ACCESS POLICY SECURITY.AUDIENCE_POLICY ON (AUDIENCE_KEYS);', '')
  assert.match(snowflakeProblems(files).join('\n'), /KNOWLEDGE\.DOCUMENTS has no row access policy/)
})

test('finds a policy that does not bind the end user to the app user', () => {
  const files = changed('03_row_access_policies.sql', 'AND E.APP_USER = CURRENT_USER()', '')
  assert.match(snowflakeProblems(files).join('\n'), /row access policy must check/)
})

test("finds a search tool that runs with the caller's rights or trusts no session attribute", () => {
  assert.match(snowflakeProblems(changed('05_search_procedure.sql', 'EXECUTE AS OWNER', 'EXECUTE AS CALLER')).join('\n'), /owner's rights/)
  const unbound = changed('05_search_procedure.sql', 'AND APP_USER = CURRENT_USER()', '')
  assert.match(snowflakeProblems(unbound).join('\n'), /bind the end user/)
})

test('finds an agent that is not secure or has a built-in search tool', () => {
  assert.match(snowflakeProblems(changed('06_agent.sql', 'SECURE AGENT', 'AGENT')).join('\n'), /secure agent/)
  const builtIn = changed(
    '06_agent.sql',
    'tool_resources:',
    '  - tool_spec:\n      type: cortex_search\n      name: knowledge\ntool_resources:',
  )
  const problems = snowflakeProblems(builtIn).join('\n')
  assert.match(problems, /exactly one tool/)
  assert.match(problems, /must not use built-in tools/)
})

test('finds the app user without the restricted session policy', () => {
  const files = changed('07_access.sql', 'ALTER USER ITSM_APP SET SESSION POLICY ITSM_ASSISTANT.SECURITY.APP_SESSION_POLICY;', '')
  assert.match(snowflakeProblems(files).join('\n'), /session policy/)
})

test('checks the procedure that opens files like the search tool', () => {
  const unbound = changed('08_source_files.sql', "AND APP_USER = CURRENT_USER()\n      AND VALID_FROM <= CURRENT_DATE()\n      AND (VALID_TO IS NULL OR VALID_TO >= CURRENT_DATE());\n\n    IF (keys IS NULL OR ARRAY_SIZE(keys) = 0) THEN\n        RETURN NULL;", "AND VALID_FROM <= CURRENT_DATE()\n      AND (VALID_TO IS NULL OR VALID_TO >= CURRENT_DATE());\n\n    IF (keys IS NULL OR ARRAY_SIZE(keys) = 0) THEN\n        RETURN NULL;")
  assert.match(snowflakeProblems(unbound).join('\n'), /AGENT\.OPEN_DOCUMENT must bind the end user/)
})

test('lets the app open files only through the procedure', () => {
  const files = changed(
    '08_source_files.sql',
    'GRANT USAGE ON PROCEDURE ITSM_ASSISTANT.AGENT.OPEN_DOCUMENT(VARCHAR) TO ROLE ASSISTANT_APP;',
    'GRANT READ ON STAGE ITSM_ASSISTANT.KNOWLEDGE.SOURCE_FILES TO ROLE ASSISTANT_APP;',
  )
  assert.match(snowflakeProblems(files).join('\n'), /ASSISTANT_APP may use only/)
})

test('finds a files table without the row access policy', () => {
  const files = changed('08_source_files.sql', 'ALTER TABLE KNOWLEDGE.FILES ADD ROW ACCESS POLICY SECURITY.AUDIENCE_POLICY ON (AUDIENCE_KEYS);', '')
  assert.match(snowflakeProblems(files).join('\n'), /KNOWLEDGE\.FILES has no row access policy/)
})

test('finds a stage that presigned links cannot open or that lives outside Snowflake', () => {
  const plain = changed('08_source_files.sql', "ENCRYPTION = (TYPE = 'SNOWFLAKE_SSE')", "ENCRYPTION = (TYPE = 'SNOWFLAKE_FULL')")
  assert.match(snowflakeProblems(plain).join('\n'), /server-side encryption/)
  const external = changed('08_source_files.sql', 'DIRECTORY = (ENABLE = TRUE)', "URL = 's3://bucket/files/'\n    DIRECTORY = (ENABLE = TRUE)")
  assert.match(snowflakeProblems(external).join('\n'), /must be internal/)
})
