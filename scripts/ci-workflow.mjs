import { VERIFY_COMMAND } from './verify-steps.mjs'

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
      current = { needs: [], setupJavaCache: false, runsMaven: false, cacheStep: null, savedKey: null, savedRestoreKeys: false, restoredKey: null, failsOnMiss: false, mayFail: false }
      jobs.set(job[1], current)
      continue
    }
    if (current === null) continue
    const needs = /^ {4}needs:\s*(.+)$/.exec(line)
    if (needs) current.needs = needs[1].replace(/^\[|\]$/g, '').split(',').map((name) => name.trim())
    if (/^ {4}continue-on-error:\s*true\s*$/.test(line)) current.mayFail = true
    if (/^\s+cache:\s*maven\s*$/.test(line)) current.setupJavaCache = true
    if (line.includes('./mvnw')) current.runsMaven = true
    const uses = /^\s+- uses:\s*actions\/cache(\/restore)?@/.exec(line)
    if (uses) current.cacheStep = uses[1] ? 'restore' : 'save'
    const key = /^\s+key:\s*(.+?)\s*$/.exec(line)
    if (key && current.cacheStep === 'save') current.savedKey = key[1]
    if (key && current.cacheStep === 'restore') current.restoredKey = key[1]
    if (/^\s+restore-keys:/.test(line) && current.cacheStep === 'save') current.savedRestoreKeys = true
    if (/^\s+fail-on-cache-miss:\s*true\s*$/.test(line)) current.failsOnMiss = true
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
  const warmer = jobs.get(MAVEN_CACHE_WARMER)
  if (warmer?.savedKey && !warmer.savedRestoreKeys) {
    problems.push(`ジョブ ${MAVEN_CACHE_WARMER} の Maven のキャッシュに restore-keys がない (pom.xml を変えるたびに空のキャッシュで Maven Central からすべて取り、429 で落ちる)`)
  }
  for (const [name, job] of jobs) {
    if (job.setupJavaCache) {
      problems.push(`ジョブ ${name} が setup-java の cache: maven を使う (キーがあると保存し直さないので、後から取ったプラグインがキャッシュに入らない)`)
    }
    if (name === MAVEN_CACHE_WARMER || !job.runsMaven) continue
    const stopsWithoutCache = job.mayFail && job.failsOnMiss
    if (!job.needs.includes(MAVEN_CACHE_WARMER) && !stopsWithoutCache) {
      problems.push(`ジョブ ${name} は Maven を使うのに ${MAVEN_CACHE_WARMER} の後に動かない (空のキャッシュで並んで Maven Central から取り、429 で落ちる)`)
    }
    if (job.restoredKey === null || job.restoredKey !== warmer?.savedKey || !job.failsOnMiss) {
      problems.push(`ジョブ ${name} は ${MAVEN_CACHE_WARMER} が保存した Maven のキャッシュを、同じキーと fail-on-cache-miss: true で戻していない`)
    }
  }
  workflow.split('\n').forEach((line, index) => {
    if (/osv-scanner/.test(line) && /pom\.xml/.test(line)) {
      problems.push(
        `${String(index + 1)} 行目で OSV-Scanner に pom.xml を読ませている (推移的な依存を解決できず、版を書いた直接の依存しか調べないのに成功する)。Maven の cyclonedx-maven-plugin:makeBom で書き出した SBOM (bom.cdx.json) を渡す`,
      )
    }
  })
  for (const script of checkScripts) {
    if (!workflow.includes(`node scripts/${script}`)) problems.push(`CI が scripts/${script} を実行していない`)
  }
  for (const [path, text] of Object.entries(documents)) {
    if (!text.includes(VERIFY_COMMAND)) problems.push(`${path} のコミット前のチェックに ${VERIFY_COMMAND} がない`)
  }
  return problems
}

export function unpinnedActions(workflows) {
  const problems = []
  for (const [path, text] of Object.entries(workflows)) {
    text.split('\n').forEach((line, index) => {
      const uses = /^\s*(?:-\s*)?uses:\s*['"]?([^\s'"#]+)/.exec(line)
      if (uses === null || uses[1].startsWith('./')) return
      if (!/@[0-9a-f]{40}$/.test(uses[1]) && !/^docker:\/\/.+@sha256:[0-9a-f]{64}$/.test(uses[1])) {
        problems.push(`${path}:${index + 1} の ${uses[1]} がコミットの SHA で固定されていない (タグは差し替えられる)`)
      }
    })
  }
  return problems
}
