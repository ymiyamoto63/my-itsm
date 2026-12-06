import assert from 'node:assert/strict'
import { test } from 'node:test'
import { apiTypes } from './api-types.mjs'

const ref = (name) => ({ $ref: `#/components/schemas/${name}` })

function spec(schemas, paths = {}) {
  return { components: { schemas }, paths }
}

test('a property that is not required may be left out, and null only when the API says so', () => {
  const types = apiTypes(
    spec({
      Thing: {
        type: 'object',
        properties: { name: { type: 'string' }, note: { type: ['string', 'null'] } },
        required: ['name'],
      },
    }),
  )
  assert.match(types, /name: string\n/)
  assert.match(types, /note\?: string \| null\n/)
})

test('an enum becomes a union of its values and a reference names the schema', () => {
  const types = apiTypes(
    spec({
      Size: { type: 'string', enum: ['SMALL', 'LARGE'] },
      Box: { type: 'object', properties: { size: { anyOf: [ref('Size'), { type: 'null' }] } } },
    }),
  )
  assert.match(types, /"Size": "SMALL" \| "LARGE"/)
  assert.match(types, /size\?: Schemas\["Size"\] \| null/)
})

test('a subtype is its parent together with its own properties', () => {
  const types = apiTypes(
    spec({
      Shape: { properties: { kind: { type: 'string' } }, required: ['kind'] },
      Circle: {
        allOf: [ref('Shape'), { type: 'object', properties: { kind: { type: 'string', enum: ['CIRCLE'] } } }],
        required: ['kind'],
      },
    }),
  )
  assert.match(types, /"Circle": Schemas\["Shape"\] & \{\n\s+kind: "CIRCLE"\n\s+\}/)
})

test('an operation lists its path and query parameters, its body and its answer', () => {
  const types = apiTypes(
    spec(
      { Thing: { type: 'object', properties: {} } },
      {
        '/api/things/{id}': {
          put: {
            parameters: [
              { in: 'path', name: 'id', required: true, schema: { type: 'string' } },
              { in: 'query', name: 'force', required: false, schema: { type: 'boolean' } },
            ],
            requestBody: { content: { 'application/json': { schema: ref('Thing') } } },
            responses: { 200: { content: { '*/*': { schema: ref('Thing') } } } },
          },
          delete: { responses: { 204: {} } },
        },
      },
    ),
  )
  assert.match(types, /"PUT \/api\/things\/\{id\}": \{\n\s+path: \{\n\s+id: string\n\s+\}/)
  assert.match(types, /query: \{\n\s+force\?: boolean\n\s+\}/)
  assert.match(types, /body: Schemas\["Thing"\]\n\s+response: Schemas\["Thing"\]/)
  assert.match(types, /"DELETE \/api\/things\/\{id\}": \{\n\s+path: never\n\s+query: never\n\s+body: never\n\s+response: never/)
})

test('a query that is one object in the description is refused, because the backend reads its properties one by one', () => {
  const filter = { type: 'object', properties: { text: { type: 'string' } } }
  const operation = (schema) => ({
    '/api/things': { get: { parameters: [{ in: 'query', name: 'filter', schema }], responses: {} } },
  })
  assert.throws(() => apiTypes(spec({ Filter: filter }, operation(ref('Filter')))), /GET \/api\/things .* filter .* @ParameterObject/)
  assert.throws(() => apiTypes(spec({}, operation(filter))), /@ParameterObject/)
  assert.doesNotThrow(() => apiTypes(spec({}, operation({ type: 'string' }))))
})
