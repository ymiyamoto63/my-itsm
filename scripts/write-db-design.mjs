import { mkdirSync, writeFileSync } from 'node:fs'
import { createRequire } from 'node:module'
import { dirname, join } from 'node:path'
import { fileURLToPath } from 'node:url'
import { erGraph, renderDbDesign } from './db-design.mjs'
import { readSchema } from './db-schema.mjs'
import { floorplanSkill } from './floorplan-checkout.mjs'

export async function writeDbDesign(paths) {
  const schema = readSchema()
  const ELK = createRequire(import.meta.url)(join(floorplanSkill(), 'assets', 'vendor', 'elk.bundled.js'))
  const layout = await new ELK().layout(erGraph(schema.tables))
  const html = renderDbDesign(schema, layout)
  for (const path of paths) {
    mkdirSync(dirname(path), { recursive: true })
    writeFileSync(path, html)
  }
  return schema
}

if (process.argv[1] === fileURLToPath(import.meta.url)) {
  const paths = process.argv.slice(2)
  if (paths.length === 0) {
    console.error('usage: node scripts/write-db-design.mjs <output.html>...')
    process.exit(2)
  }
  const schema = await writeDbDesign(paths)
  console.log(`DB design of ${String(schema.tables.length)} tables written to ${paths.join(', ')}`)
}
