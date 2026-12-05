import assert from 'node:assert/strict'
import { test } from 'node:test'
import { nginxLocations, uploadPaths, uploadProblems } from './upload-limits.mjs'

test('finds the endpoints that take a file, raw bytes or a stream as their body', () => {
  const source = `
    @RestController
    @RequestMapping("/api/services/{key}/articles")
    class ArticleController {
        @PostMapping
        ArticleResponse create(@RequestBody ArticleRequest request) {
        }

        @PutMapping("/{id}/thumbnail")
        ArticleResponse setThumbnail(@PathVariable String key, @PathVariable("id") UUID id, InputStream image)
                throws IOException {
        }

        @PostMapping(value = "/mail", consumes = "message/rfc822")
        MailResponse receive(@RequestBody byte[] raw) {
        }

        @PostMapping("/files")
        FileResponse upload(@RequestParam MultipartFile file) {
        }
    }`
  assert.deepEqual(uploadPaths(source), [
    '/api/services/{key}/articles/{id}/thumbnail',
    '/api/services/{key}/articles/mail',
    '/api/services/{key}/articles/files',
  ])
})

test('reports an upload whose nginx location does not raise the body limit', () => {
  const locations = nginxLocations(`
    location ~ ^/api/attachments$ { client_max_body_size 11m; }
    location ~ ^/api/attachments/[^/]+$ { proxy_max_temp_file_size 0; }
    location ~ ^/api/services/[^/]+/thumbnail$ { client_max_body_size 3m; }
    location = /api/another { client_max_body_size 3m; }
    location ~ ^/api/ { proxy_pass http://backend:8080; }`)

  assert.deepEqual(
    uploadProblems(
      ['/api/attachments', '/api/services/{key}/thumbnail', '/api/attachments/{id}', '/api/other'],
      locations,
    ),
    [
      '/api/attachments/{id}: takes a request body larger than nginx allows by default; give it a location with client_max_body_size in frontend/nginx.conf',
      '/api/other: takes a request body larger than nginx allows by default; give it a location with client_max_body_size in frontend/nginx.conf',
    ],
  )
})
