export const APP_ROLE = 'ASSISTANT_APP'
export const APP_USER = 'ITSM_APP'
export const SEARCH_TOOL = 'ITSM_ASSISTANT.AGENT.SEARCH_KNOWLEDGE'

const APP_GRANTS = [
  /^USAGE ON WAREHOUSE ASSISTANT_WH$/,
  /^USAGE ON DATABASE ITSM_ASSISTANT$/,
  /^USAGE ON SCHEMA ITSM_ASSISTANT\.AGENT$/,
  /^USAGE ON AGENT ITSM_ASSISTANT\.AGENT\.\w+$/,
  /^USAGE ON PROCEDURE ITSM_ASSISTANT\.AGENT\.SEARCH_KNOWLEDGE\(VARCHAR\)$/,
  /^USAGE ON PROCEDURE ITSM_ASSISTANT\.AGENT\.OPEN_DOCUMENT\(VARCHAR\)$/,
  /^DATABASE ROLE SNOWFLAKE\.CORTEX_AGENT_USER$/,
]
const SESSION_ATTRIBUTE = "SYS_CONTEXT('SNOWFLAKE$SESSION_ATTRIBUTES', 'end_user_id')"

function statements(files) {
  return files.flatMap(({ path, sql }) => {
    const found = []
    let rest = sql
    while (rest.trim() !== '') {
      const dollar = rest.indexOf('$$')
      const semicolon = rest.indexOf(';')
      let end = semicolon
      if (dollar >= 0 && (semicolon < 0 || dollar < semicolon)) {
        const close = rest.indexOf('$$', dollar + 2)
        end = close < 0 ? -1 : rest.indexOf(';', close + 2)
      }
      if (end < 0) end = rest.length
      found.push({ path, text: rest.slice(0, end).trim() })
      rest = rest.slice(end + 1)
    }
    return found.filter((statement) => statement.text !== '')
  })
}

const flat = (text) => text.replace(/\s+/g, ' ').trim()

function appGrantProblems(all) {
  return all.flatMap(({ path, text }) => {
    const grant = new RegExp(`^GRANT (.+) TO ROLE ${APP_ROLE}$`, 'i').exec(flat(text))
    if (grant === null) return []
    return APP_GRANTS.some((allowed) => allowed.test(grant[1]))
      ? []
      : [`${path}: ${APP_ROLE} may use only the warehouse, the agent and the search tool, not "${grant[1]}"`]
  })
}

function rowAccessProblems(all) {
  const policies = all.filter(({ text }) => /^ALTER TABLE \S+ ADD ROW ACCESS POLICY /i.test(flat(text)))
  const guarded = new Set(policies.map(({ text }) => /^ALTER TABLE (\S+)/i.exec(flat(text))[1].toUpperCase()))
  const tables = all.flatMap(({ path, text }) => {
    const table = /^CREATE (?:OR REPLACE )?TABLE (?:IF NOT EXISTS )?(KNOWLEDGE\.\w+)/i.exec(flat(text))
    return table === null ? [] : [{ path, name: table[1].toUpperCase() }]
  })
  const problems = tables
    .filter(({ name }) => !guarded.has(name))
    .map(({ path, name }) => `${path}: the table ${name} has no row access policy`)
  for (const { path, text } of all.filter(({ text }) => /^CREATE (?:OR REPLACE )?ROW ACCESS POLICY /i.test(flat(text)))) {
    if (!text.includes(SESSION_ATTRIBUTE) || !/CURRENT_USER\(\)/i.test(text)) {
      problems.push(`${path}: a row access policy must check both the end user's session attribute and CURRENT_USER()`)
    }
  }
  return problems
}

function procedureProblems(all) {
  return all.flatMap(({ path, text }) => {
    const procedure = /^CREATE (?:OR REPLACE )?PROCEDURE (AGENT\.\S+?)\(/i.exec(flat(text))
    if (procedure === null) return []
    const problems = []
    if (!/\bEXECUTE AS OWNER\b/i.test(text)) problems.push(`${path}: the procedure ${procedure[1]} must run with its owner's rights`)
    if (!text.includes(SESSION_ATTRIBUTE)) problems.push(`${path}: the procedure ${procedure[1]} must read the end user from the session attribute`)
    if (!/APP_USER = CURRENT_USER\(\)/i.test(text)) problems.push(`${path}: the procedure ${procedure[1]} must bind the end user to CURRENT_USER()`)
    return problems
  })
}

function stageProblems(all) {
  return all.flatMap(({ path, text }) => {
    const stage = /^CREATE (?:OR REPLACE )?STAGE (?:IF NOT EXISTS )?(\S+)/i.exec(flat(text))
    if (stage === null) return []
    const problems = []
    if (!/ENCRYPTION = \(TYPE = 'SNOWFLAKE_SSE'\)/i.test(flat(text))) {
      problems.push(`${path}: the stage ${stage[1]} must use server-side encryption, or presigned links cannot open its files`)
    }
    if (/\bURL\s*=/i.test(text)) problems.push(`${path}: the stage ${stage[1]} must be internal`)
    return problems
  })
}

function agentProblems(all) {
  const agents = all.filter(({ text }) => /^CREATE (?:OR REPLACE )?(?:SECURE )?AGENT /i.test(flat(text)))
  return agents.flatMap(({ path, text }) => {
    const problems = []
    if (!/^CREATE (?:OR REPLACE )?SECURE AGENT /i.test(flat(text))) problems.push(`${path}: the agent must be a secure agent`)
    const types = [...text.matchAll(/^\s*(?:- )?type:\s*"?([\w-]+)"?\s*$/gm)].map((match) => match[1])
    const tools = (text.match(/tool_spec:/g) ?? []).length
    if (tools !== 1) problems.push(`${path}: the agent must have exactly one tool, the search tool, not ${tools}`)
    if (types.some((type) => type.startsWith('cortex_') || type === 'data_to_chart')) {
      problems.push(`${path}: the agent must not use built-in tools, which read with the owner's rights for every end user`)
    }
    if (!/^\s*type:\s*"?procedure"?\s*$/m.test(text) || !text.includes(`identifier: ${SEARCH_TOOL}`)) {
      problems.push(`${path}: the agent's only tool must be the procedure ${SEARCH_TOOL}`)
    }
    return problems
  })
}

function sessionPolicyProblems(all) {
  const attached = all.some(({ text }) => new RegExp(`^ALTER USER ${APP_USER} SET SESSION POLICY `, 'i').test(flat(text)))
  const restricted = all.some(({ text }) => /^CREATE SESSION POLICY .*AGENT_RESTRICTED_SESSION_SCOPE\s*=/i.test(flat(text)))
  return attached && restricted ? [] : [`snowflake/setup: ${APP_USER} must have a session policy with AGENT_RESTRICTED_SESSION_SCOPE`]
}

export function snowflakeProblems(files) {
  const all = statements(files)
  if (all.length === 0) return ['snowflake/setup: no SQL files']
  return [
    ...appGrantProblems(all),
    ...rowAccessProblems(all),
    ...procedureProblems(all),
    ...stageProblems(all),
    ...agentProblems(all),
    ...sessionPolicyProblems(all),
  ]
}
