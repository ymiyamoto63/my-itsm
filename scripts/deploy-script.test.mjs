import assert from 'node:assert/strict'
import { execFileSync, spawnSync } from 'node:child_process'
import { chmodSync, cpSync, mkdtempSync, readFileSync, writeFileSync } from 'node:fs'
import { tmpdir } from 'node:os'
import { join } from 'node:path'
import { test } from 'node:test'

const fakeDocker = `#!/usr/bin/env bash
echo "$*" >> "$FAKE_DOCKER_LOG"
if [ "$1" = images ]; then printf '%s\\n' $FAKE_DOCKER_IMAGES; fi
exit 0
`

function deploy(tag, images, baseUrl = 'http://example.test') {
  const root = mkdtempSync(join(tmpdir(), 'deploy-'))
  const bin = join(root, 'bin')
  const app = join(root, 'app')
  execFileSync('mkdir', ['-p', bin, join(app, 'deploy')])
  cpSync('deploy/deploy.sh', join(app, 'deploy', 'deploy.sh'))
  writeFileSync(join(bin, 'docker'), fakeDocker)
  chmodSync(join(bin, 'docker'), 0o755)
  writeFileSync(join(app, 'images.tar.gz'), execFileSync('gzip', ['-c'], { input: '' }))
  writeFileSync(join(app, '.env'), `IMAGE_TAG=old\nCOMPOSE_FILE=old.yaml\nAPP_BASE_URL=${baseUrl}\n`)
  const log = join(root, 'docker.log')
  writeFileSync(log, '')
  const result = spawnSync('bash', [join(app, 'deploy', 'deploy.sh'), tag], {
    encoding: 'utf8',
    env: { ...process.env, PATH: `${bin}:${process.env.PATH}`, FAKE_DOCKER_LOG: log, FAKE_DOCKER_IMAGES: images.join(' ') },
  })
  return { status: result.status, stderr: result.stderr, docker: readFileSync(log, 'utf8'), env: readFileSync(join(app, '.env'), 'utf8') }
}

test('the first deploy succeeds when there are no old images to remove', () => {
  const run = deploy('new', ['my-itsm-backend:new', 'my-itsm-web:new', 'postgres:18'])
  assert.equal(run.status, 0, run.stderr)
  assert.doesNotMatch(run.docker, /^rmi/m)
  assert.match(run.env, /^IMAGE_TAG=new$/m)
  assert.doesNotMatch(run.env, /^IMAGE_TAG=old$/m)
})

test('a later deploy removes only the images of the older versions', () => {
  const run = deploy('new', ['my-itsm-backend:new', 'my-itsm-web:new', 'my-itsm-backend:old', 'my-itsm-web:old', 'postgres:18'])
  assert.equal(run.status, 0, run.stderr)
  assert.match(run.docker, /^rmi my-itsm-backend:old my-itsm-web:old$/m)
})

test('a deploy over HTTP publishes the web server without the TLS proxy', () => {
  const run = deploy('new', [])
  assert.equal(run.status, 0, run.stderr)
  assert.match(run.env, /^COMPOSE_FILE=compose\.yaml:deploy\/compose\.deploy\.yaml$/m)
  assert.doesNotMatch(run.env, /^COMPOSE_FILE=old\.yaml$/m)
})

test('a deploy over HTTPS puts the TLS proxy in front of the web server', () => {
  const run = deploy('new', [], 'https://demo.example.test')
  assert.equal(run.status, 0, run.stderr)
  assert.match(run.env, /^COMPOSE_FILE=compose\.yaml:deploy\/compose\.deploy\.yaml:deploy\/compose\.https\.yaml$/m)
  assert.match(run.env, /^APP_HOST=demo\.example\.test$/m)
})
