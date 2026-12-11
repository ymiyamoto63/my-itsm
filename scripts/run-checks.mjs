import { spawn } from 'node:child_process'
import { readdirSync } from 'node:fs'
import { checkScripts, report } from './checks.mjs'

function run(script) {
  return new Promise((resolve) => {
    const child = spawn(process.execPath, [`scripts/${script}`], { stdio: ['ignore', 'pipe', 'pipe'] })
    let output = ''
    child.stdout.on('data', (chunk) => (output += chunk))
    child.stderr.on('data', (chunk) => (output += chunk))
    child.on('close', (status) => resolve({ script, status, output }))
  })
}

const results = await Promise.all(checkScripts(readdirSync('scripts')).map(run))
console.log(report(results))
process.exit(results.some((result) => result.status !== 0) ? 1 : 0)
