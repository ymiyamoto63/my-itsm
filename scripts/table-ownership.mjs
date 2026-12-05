const FEATURE_SOURCE = /^backend\/src\/main\/java\/com\/example\/backend\/(shared|[a-z]+\/[a-z]+)\/(?:web|application|domain|infrastructure)\//
const FEATURE_IMPORT = /^import (?:static )?com\.example\.backend\.(shared|[a-z]+\.[a-z]+)\./gm
const TABLE_REFERENCE = /\b(INSERT\s+INTO|FROM|JOIN|UPDATE)\s+([a-z_][a-z0-9_]*)/gi
const CREATED_TABLE = /\bCREATE\s+TABLE\s+(?:IF\s+NOT\s+EXISTS\s+)?([a-z_][a-z0-9_]*)/gi

export function createdTables(migrations) {
  return new Set(migrations.flatMap((sql) => [...sql.matchAll(CREATED_TABLE)].map((match) => match[1].toLowerCase())))
}

function featureOf(path) {
  return FEATURE_SOURCE.exec(path)?.[1].replace('/', '.') ?? null
}

export function tableOwners(sources, tables) {
  const owners = new Map()
  for (const { path, text } of sources) {
    const feature = featureOf(path)
    if (feature === null || feature === 'shared') continue
    for (const match of text.matchAll(TABLE_REFERENCE)) {
      const table = match[2].toLowerCase()
      if (tables.has(table) && /^insert/i.test(match[1])) owners.set(table, [...new Set([...(owners.get(table) ?? []), feature])].sort())
    }
  }
  return owners
}

export function tableOwnershipProblems(sources, tables) {
  const imports = new Map()
  const inserts = tableOwners(sources, tables)
  const references = []
  const problems = []
  for (const { path, text } of sources) {
    const feature = featureOf(path)
    if (feature === null && [...text.matchAll(TABLE_REFERENCE)].some((match) => tables.has(match[2].toLowerCase()))) {
      problems.push(`${path} が表を使うが、機能 (<グループ>/<機能>/) の中にない。持ち主の機能を決められない`)
    }
    if (feature === null || feature === 'shared') continue
    const imported = imports.get(feature) ?? new Set()
    for (const match of text.matchAll(FEATURE_IMPORT)) imported.add(match[1])
    imports.set(feature, imported)
    for (const match of text.matchAll(TABLE_REFERENCE)) {
      const table = match[2].toLowerCase()
      if (!tables.has(table)) continue
      references.push({ feature, table, path })
    }
  }
  for (const [table, owners] of [...inserts].sort(([a], [b]) => a.localeCompare(b))) {
    if (owners.length > 1) problems.push(`表 ${table} に複数の機能 (${owners.join(', ')}) が行を足している。持ち主の機能を 1 つにする`)
  }
  const reported = new Set()
  for (const { feature, table, path } of references) {
    const owners = inserts.get(table)
    if (owners === undefined || owners.includes(feature)) continue
    const owner = owners[0]
    const key = `${feature} ${table}`
    if (imports.get(feature)?.has(owner) || reported.has(key)) continue
    reported.add(key)
    problems.push(`${path} が機能 ${owner} の表 ${table} を使うが、${feature} は ${owner} に依存していない (ArchUnit から見えない依存になる)`)
  }
  return problems
}
