export function redMainOf(runs) {
  const latest = runs.workflow_runs.find((run) => run.conclusion === 'success' || run.conclusion === 'failure')
  if (latest?.conclusion !== 'failure') return []
  return [
    `main の CI が ${latest.head_sha.slice(0, 7)} で落ちている (${latest.html_url})。直す PR にラベル full-ci を付け、E2E まで流して直す`,
  ]
}
