import assert from 'node:assert/strict'
import { spawnSync } from 'node:child_process'
import { mkdtempSync, readFileSync } from 'node:fs'
import { tmpdir } from 'node:os'
import { join } from 'node:path'
import { test } from 'node:test'

function quiet(script) {
  const logs = mkdtempSync(join(tmpdir(), 'quiet-'))
  const result = spawnSync('bash', ['scripts/quiet.sh', 'bash', '-c', script], { encoding: 'utf8', env: { ...process.env, QUIET_LOG_DIR: logs } })
  const log = /log: (\S+)\)/.exec(result.stdout)[1]
  return { status: result.status, stdout: result.stdout, log: readFileSync(log, 'utf8') }
}

test('prints one line for a passing command and keeps its output in the log', () => {
  const run = quiet('seq 3')
  assert.equal(run.status, 0)
  assert.match(run.stdout, /^ok: bash -c seq 3 \(log: \S+\)\n$/)
  assert.equal(run.log, '1\n2\n3\n')
})

test('prints the error lines and the end of the log for a failing command, with its status', () => {
  const noise = Array.from({ length: 100 }, (_, index) => `noise ${index}`).join('; echo ')
  const run = quiet(`echo ${noise}; echo "[ERROR] broken" >&2; echo "Tests run: 3, Failures: 1"; for i in $(seq 50); do echo tail $i; done; exit 3`)
  assert.equal(run.status, 3)
  assert.match(run.stdout, /^failed with 3: /)
  assert.match(run.stdout, /\d+:\[ERROR\] broken/)
  assert.match(run.stdout, /\d+:Tests run: 3, Failures: 1/)
  assert.match(run.stdout, /tail 50/)
  assert.doesNotMatch(run.stdout, /noise 0\n/)
  assert.match(run.log, /noise 0\n/)
})
