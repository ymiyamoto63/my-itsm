import assert from 'node:assert/strict'
import { test } from 'node:test'
import { maskedPatterns, secretPathProblems, secretPaths, secretRoutes } from './secret-paths.mjs'

const masking = `
map $request_uri $logged_request_uri {
    default $request_uri;
    ~^(?<secret_path>/(?:api/)?(?:webhooks|alert-intake|account-setup)/)[^/?]+(?<after_secret>.*)$ \${secret_path}***\${after_secret};
}
server {
    access_log /var/log/nginx/access.log masked;
}`

test('finds the paths that carry a secret or a token', () => {
  const source = `
    @RestController
    @RequestMapping("/api/services/{key}/hooks")
    class HookController {
        @PostMapping("/{secret}")
        void receive(@PathVariable String secret) {
        }

        @GetMapping("/{id}")
        Hook read(@PathVariable UUID id) {
        }
    }
    class OtherController {
        @PostMapping(value = "/api/alert-intake/{token}", consumes = "application/json")
        void alert() {
        }
    }`
  assert.deepEqual(secretPaths(source), ['/api/services/{key}/hooks/{secret}', '/api/services/{key}/hooks/api/alert-intake/{token}'])
})

test('finds the pages whose address carries a token', () => {
  const source = `
    export const routes = [
      { path: '/account-setup/:token', name: 'account-setup' },
      { path: '/requests/:key', name: 'request' },
    ]`
  assert.deepEqual(secretRoutes(source), ['/account-setup/{token}'])
})

test('reads the patterns of the masking map', () => {
  assert.deepEqual(maskedPatterns(masking), ['^(?<secret_path>/(?:api/)?(?:webhooks|alert-intake|account-setup)/)[^/?]+(?<after_secret>.*)$'])
})

test('accepts secret paths that the log masks', () => {
  assert.deepEqual(secretPathProblems(['/api/webhooks/{secret}', '/api/alert-intake/{secret}', '/account-setup/{token}'], { 'nginx.conf': masking }), [])
})

test('fails for a secret path that the log would show, and for a log without the masked format', () => {
  assert.equal(secretPathProblems(['/api/mail-hooks/{secret}'], { 'nginx.conf': masking }).length, 1)
  assert.equal(secretPathProblems(['/api/webhooks/{secret}'], { 'nginx.conf': masking.replace(' masked;', ';') }).length, 1)
})
