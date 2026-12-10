import { readFileSync } from 'node:fs'
import { join } from 'node:path'
import { bundleSizeProblems, gzippedSize, initialAssets } from './bundle-size.mjs'

const dist = 'frontend/dist'
const assets = initialAssets(readFileSync(join(dist, 'index.html'), 'utf8'))
const sizes = Object.fromEntries(
  Object.entries(assets).map(([kind, files]) => [
    kind,
    files.reduce((total, file) => total + gzippedSize(readFileSync(join(dist, file))), 0),
  ]),
)
console.log(`first page load (gzipped): ${sizes.script} bytes of script, ${sizes.style} bytes of style`)
const problems = bundleSizeProblems(sizes)
for (const problem of problems) console.error(problem)
process.exit(problems.length > 0 ? 1 : 0)
