function namesIn(cell) {
  if (cell.startsWith('(')) return []
  return cell
    .split(',')
    .map((name) => name.trim())
    .filter((name) => name !== '')
}

function difference(written, actual) {
  return {
    unknown: written.filter((name) => !actual.includes(name)),
    missing: actual.filter((name) => !written.includes(name)),
  }
}

export function architectureDocProblems(markdown, backend, frontend) {
  const rows = new Map()
  for (const line of markdown.split('\n')) {
    const row = line.match(/^\| `([a-z]+)`(?: \/ `([a-z-]+)`)? \| [^|]+ \| ([^|]+) \| ([^|]+) \|$/)
    if (row === null) continue
    const [, group, frontendGroup, backendCell, frontendCell] = row
    rows.set(group, {
      frontendGroup: frontendGroup ?? group,
      backend: namesIn(backendCell.trim()),
      frontend: namesIn(frontendCell.trim()),
    })
  }
  const problems = []
  for (const group of Object.keys(backend)) {
    if (!rows.has(group)) problems.push(`docs/architecture.md: the group ${group} is missing from the table of groups`)
  }
  for (const [group, row] of rows) {
    if (!(group in backend)) {
      problems.push(`docs/architecture.md: the group ${group} has no backend package`)
      continue
    }
    const sides = [
      ['backend', row.backend, backend[group]],
      ['frontend', row.frontend, frontend[row.frontendGroup] ?? []],
    ]
    for (const [side, written, actual] of sides) {
      const { unknown, missing } = difference(written, actual)
      for (const name of unknown) problems.push(`docs/architecture.md: the ${side} feature ${group}/${name} does not exist`)
      for (const name of missing) problems.push(`docs/architecture.md: the ${side} feature ${group}/${name} is not listed`)
    }
  }
  return problems
}
