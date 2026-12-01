import { execFileSync } from 'node:child_process'
import { existsSync, readFileSync } from 'node:fs'

const FORBIDDEN = ['anNt', 'amlyYQ==', 'YXRsYXNzaWFu', 'Y29uZmx1ZW5jZQ==', 'b3BzZ2VuaWU=', '5pys5a62'].map((encoded) =>
  Buffer.from(encoded, 'base64').toString('utf8'),
)
const TEXT = /\.(java|ts|mts|js|mjs|vue|sql|json|css|html|yml|yaml|properties|md|xml|sh|txt)$|(^|\/)(Dockerfile|\.env\.example)$/
const files = execFileSync('git', ['ls-files', '-z', '--cached', '--others', '--exclude-standard'], { encoding: 'utf8' })
  .split('\0')
  .filter((path) => TEXT.test(path) && !path.endsWith('package-lock.json') && existsSync(path))
const problems = files.flatMap((path) =>
  readFileSync(path, 'utf8')
    .split('\n')
    .flatMap((line, index) =>
      FORBIDDEN.filter((word) => line.toLowerCase().includes(word)).map(
        (word) => `${path}:${index + 1}: 特定の製品を指す語 (${Buffer.from(word).toString('base64')}) が残っている`,
      ),
    ),
)
for (const problem of problems) console.error(problem)
process.exit(problems.length > 0 ? 1 : 0)
