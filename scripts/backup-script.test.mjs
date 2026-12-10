import assert from 'node:assert/strict'
import { spawnSync } from 'node:child_process'
import { chmodSync, mkdtempSync, readdirSync, readFileSync, utimesSync, writeFileSync } from 'node:fs'
import { tmpdir } from 'node:os'
import { join } from 'node:path'
import { test } from 'node:test'

const fakeDocker = `#!/usr/bin/env bash
echo "$*" >> "$FAKE_DOCKER_LOG"
printf 'dump of the database'
`

function backup(keepDays, oldDumps) {
  const root = mkdtempSync(join(tmpdir(), 'backup-'))
  const bin = join(root, 'bin')
  const backups = join(root, 'backups')
  spawnSync('mkdir', ['-p', bin, backups])
  writeFileSync(join(bin, 'docker'), fakeDocker)
  chmodSync(join(bin, 'docker'), 0o755)
  for (const [name, days] of oldDumps) {
    writeFileSync(join(backups, name), 'old')
    const time = new Date(Date.now() - days * 24 * 60 * 60 * 1000)
    utimesSync(join(backups, name), time, time)
  }
  const log = join(root, 'docker.log')
  writeFileSync(log, '')
  const result = spawnSync('bash', ['deploy/backup.sh', backups, String(keepDays)], {
    encoding: 'utf8',
    env: { ...process.env, PATH: `${bin}:${process.env.PATH}`, FAKE_DOCKER_LOG: log },
  })
  return { ...result, backups, docker: readFileSync(log, 'utf8') }
}

test('the backup writes a custom-format dump of the database and names it after the time', () => {
  const result = backup(14, [])

  assert.equal(result.status, 0, result.stderr)
  assert.match(result.docker, /^compose exec -T db sh -c pg_dump .*--format=custom/)
  const [dump] = readdirSync(result.backups)
  assert.match(dump, /^my-itsm-\d{8}T\d{6}Z\.dump$/)
  assert.equal(readFileSync(join(result.backups, dump), 'utf8'), 'dump of the database')
  assert.equal(result.stdout.trim(), join(result.backups, dump))
})

test('the backup deletes only the dumps older than the days to keep', () => {
  const result = backup(7, [
    ['my-itsm-20260101T000000Z.dump', 9],
    ['my-itsm-20260102T000000Z.dump', 3],
    ['notes.txt', 30],
  ])

  assert.equal(result.status, 0, result.stderr)
  const left = readdirSync(result.backups).sort()
  assert.equal(left.length, 3)
  assert.ok(left.includes('my-itsm-20260102T000000Z.dump'))
  assert.ok(left.includes('notes.txt'))
  assert.ok(!left.includes('my-itsm-20260101T000000Z.dump'))
})
