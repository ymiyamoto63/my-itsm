import { execFileSync } from 'node:child_process'
import { renderReport } from './evidence.mjs'
import { gitTree, readRequirements } from './requirement-sources.mjs'

const GATE = 'CI passed'
const git = (...args) => execFileSync('git', args, { encoding: 'utf8' }).trim()
const commit = git('rev-parse', process.argv[2] ?? 'HEAD')
const repository = /([^/:]+\/[^/]+?)(?:\.git)?$/.exec(git('remote', 'get-url', 'origin'))[1]

async function gateOf(sha) {
  const headers = { Accept: 'application/vnd.github+json' }
  if (process.env.GITHUB_TOKEN) headers.Authorization = `Bearer ${process.env.GITHUB_TOKEN}`
  try {
    const response = await fetch(
      `https://api.github.com/repos/${repository}/commits/${sha}/check-runs?check_name=${encodeURIComponent(GATE)}`,
      { headers },
    )
    if (!response.ok) return { conclusion: 'unknown' }
    const [run] = (await response.json()).check_runs
    if (run === undefined) return { conclusion: 'unknown' }
    if (run.status !== 'completed') return { conclusion: 'pending', url: run.html_url }
    return { conclusion: run.conclusion === 'success' ? 'success' : 'failure', url: run.html_url }
  } catch {
    return { conclusion: 'unknown' }
  }
}

const { problems, requirements } = readRequirements(gitTree(commit))
for (const problem of problems) console.error(problem)
console.log(renderReport({ requirements, commit, ci: await gateOf(commit) }))
process.exit(problems.length > 0 ? 1 : 0)
