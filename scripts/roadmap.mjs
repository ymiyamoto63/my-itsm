const UNIT_ROW = /^\| (\d+-\d+) \|.*\| ([^|]+) \|\s*$/
const CHECKLIST = /^- \[( |x)\] フェーズ (\d+-\d+)(?: \(|$)/

export function roadmapProblems(markdown) {
  const units = new Map()
  const checked = new Set()
  const unchecked = new Set()
  for (const line of markdown.split('\n')) {
    const row = UNIT_ROW.exec(line)
    if (row) units.set(row[1], row[2].trim())
    const item = CHECKLIST.exec(line)
    if (item) (item[1] === 'x' ? checked : unchecked).add(item[2])
  }
  const problems = []
  for (const [unit, state] of units) {
    const done = state.startsWith('完了')
    if (done && unchecked.has(unit)) {
      problems.push(`フェーズ ${unit} は完了なのに、未チェックの「- [ ] フェーズ ${unit}」が残っている`)
    }
    if (done && !checked.has(unit)) {
      problems.push(`フェーズ ${unit} は完了なのに、「- [x] フェーズ ${unit}」がない`)
    }
    if (!done && checked.has(unit)) {
      problems.push(`フェーズ ${unit} はチェック済みなのに、表の状態が「${state}」のまま`)
    }
  }
  return problems
}
