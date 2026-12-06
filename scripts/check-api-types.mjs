import { readFileSync, writeFileSync } from 'node:fs'
import { apiTypes } from './api-types.mjs'

const SPEC = 'docs/openapi.json'
const TYPES = 'frontend/src/shared/api/api-types.ts'

const expected = apiTypes(JSON.parse(readFileSync(SPEC, 'utf8')))
if (process.argv.includes('--write')) {
  writeFileSync(TYPES, expected)
} else if (readFileSync(TYPES, 'utf8') !== expected) {
  console.error(`${TYPES} is not made from ${SPEC}: run node scripts/check-api-types.mjs --write`)
  process.exit(1)
}
