export const CHECKS_RUN_ONLY_ON_REQUEST = ['check-floorplan.mjs']
export const GATE_JOB = 'ci-passed'
export const MAVEN_CACHE_WARMER = 'backend'

function jobsOf(workflow) {
  const jobs = new Map()
  let inJobs = false
  let current = null
  for (const line of workflow.split('\n')) {
    if (/^\S/.test(line)) {
      inJobs = line === 'jobs:'
      current = null
      continue
    }
    if (!inJobs) continue
    const job = /^ {2}([\w-]+):\s*$/.exec(line)
    if (job) {
      current = { needs: [], cachesMaven: false }
      jobs.set(job[1], current)
      continue
    }
    if (current === null) continue
    const needs = /^ {4}needs:\s*(.+)$/.exec(line)
    if (needs) current.needs = needs[1].replace(/^\[|\]$/g, '').split(',').map((name) => name.trim())
    if (/^\s+cache:\s*maven\s*$/.test(line)) current.cachesMaven = true
  }
  return jobs
}

export function workflowProblems({ workflow, checkScripts, documents }) {
  const problems = []
  const jobs = jobsOf(workflow)
  const gate = jobs.get(GATE_JOB)
  if (gate === undefined) {
    problems.push(`ジョブ ${GATE_JOB} がない`)
  } else {
    for (const name of jobs.keys()) {
      if (name !== GATE_JOB && !gate.needs.includes(name)) problems.push(`${GATE_JOB} の needs にジョブ ${name} がない (失敗してもマージを止めない)`)
    }
  }
  for (const [name, job] of jobs) {
    if (name !== MAVEN_CACHE_WARMER && job.cachesMaven && !job.needs.includes(MAVEN_CACHE_WARMER)) {
      problems.push(`ジョブ ${name} は Maven のキャッシュを使うのに ${MAVEN_CACHE_WARMER} の後に動かない (空のキャッシュで並んで Maven Central から取り、429 で落ちる)`)
    }
  }
  for (const script of checkScripts.filter((name) => !CHECKS_RUN_ONLY_ON_REQUEST.includes(name))) {
    if (!workflow.includes(`node scripts/${script}`)) problems.push(`CI が scripts/${script} を実行していない`)
    for (const [path, text] of Object.entries(documents)) {
      if (!text.includes(`node scripts/${script}`)) problems.push(`${path} のコミット前のチェックに scripts/${script} がない`)
    }
  }
  return problems
}
