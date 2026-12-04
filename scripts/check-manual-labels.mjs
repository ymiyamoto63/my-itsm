import { readdirSync, readFileSync } from 'node:fs'
import { join } from 'node:path'
import { unknownLabels } from './manual-labels.mjs'

const MANUAL = 'frontend/src/app/manual-messages.ts'
const GLOSSARY = 'frontend/src/app/glossary-messages.ts'
const screenFiles = (dir) =>
  readdirSync(dir, { withFileTypes: true }).flatMap((entry) => {
    const path = join(dir, entry.name)
    if (entry.isDirectory()) return entry.name === '__tests__' ? [] : screenFiles(path)
    return /\.(ts|vue)$/.test(entry.name) && path !== MANUAL && path !== GLOSSARY ? [path] : []
  })
const screens = screenFiles('frontend/src').map((path) => readFileSync(path, 'utf8'))
const problems = unknownLabels(readFileSync(MANUAL, 'utf8'), screens).map(
  (label) => `${MANUAL}: 「${label}」 is not shown on any screen; quote only labels the screens show`,
)
for (const problem of problems) console.error(problem)
process.exit(problems.length > 0 ? 1 : 0)
