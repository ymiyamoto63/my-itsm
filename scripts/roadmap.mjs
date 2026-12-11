const UNIT_ROW = /^\| (\d+-\d+) \|.*\| ([^|]+) \|\s*$/
const PHASE_ROW = /^\| (\d+)\. [^|]*\|.*\| ([^|]+) \|\s*$/
const CHECKLIST = /^- \[( |x)\] フェーズ (\d+-\d+)(?: \(|$)/
const DONE_ITEM = /^- \[x\] (.*)$/
const PENDING_AUDIT = /^- \[ \] フェーズ (\d+) の完了時の全体の点検$/

export function roadmapProblems(markdown) {
  const units = new Map()
  const phases = new Map()
  const checked = new Set()
  const unchecked = new Set()
  const pendingAudits = new Set()
  const leftovers = []
  for (const line of markdown.split('\n')) {
    const row = UNIT_ROW.exec(line)
    if (row) units.set(row[1], row[2].trim())
    const phase = PHASE_ROW.exec(line)
    if (phase) phases.set(phase[1], phase[2].trim())
    const item = CHECKLIST.exec(line)
    if (item) (item[1] === 'x' ? checked : unchecked).add(item[2])
    const done = DONE_ITEM.exec(line)
    if (done && !item) leftovers.push(done[1])
    const audit = PENDING_AUDIT.exec(line)
    if (audit) pendingAudits.add(audit[1])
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
  for (const [phase, state] of phases) {
    const states = [...units].filter(([unit]) => unit.split('-')[0] === phase).map(([, unitState]) => unitState)
    if (states.length === 0) continue
    const allDone = states.every((unitState) => unitState.startsWith('完了'))
    if (allDone && !state.startsWith('完了')) {
      problems.push(`フェーズ ${phase} の小フェーズはすべて完了なのに、表の状態が「${state}」のまま`)
    }
    if (!allDone && state.startsWith('完了')) {
      problems.push(`フェーズ ${phase} は完了なのに、完了していない小フェーズがある`)
    }
  }
  for (const [phase, state] of phases) {
    if (state.startsWith('完了') && !pendingAudits.has(phase)) {
      problems.push(
        `フェーズ ${phase} は完了なのに、「- [ ] フェーズ ${phase} の完了時の全体の点検」がない。点検を終えたなら、フェーズの行・内訳・設計の節・チェックの行を消す`,
      )
    }
  }
  for (const leftover of leftovers) {
    problems.push(`終えた作業「${leftover}」が残っている。記録は PR に書き、ロードマップからは消す`)
  }
  return problems
}
