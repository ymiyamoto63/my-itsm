import { execFileSync, spawnSync } from 'node:child_process'
import { existsSync, readFileSync } from 'node:fs'
import { changedMutatedClasses, featureOf } from '../scripts/mutation-scope.mjs'
const git = (...a) => execFileSync('git', a, { encoding: 'utf8' })
const paths = git('diff', '--name-only', 'HEAD^', 'HEAD', '--', 'backend/src/main/java').split('\n').filter(Boolean)
const classes = changedMutatedClasses(paths, existsSync)
const tests = process.argv[2] === 'all' ? 'com.example.backend.*' : [...new Set(classes.map((c) => featureOf(c)))].join(',')
console.log(`CLASSES ${classes.length} TESTS ${tests}`)
const step = (name, args) => {
  const start = Date.now()
  const r = spawnSync('./mvnw', ['-B', ...args], { cwd: 'backend', encoding: 'utf8', maxBuffer: 1 << 30 })
  console.log(`STEP ${name} ${Math.round((Date.now() - start) / 1000)}s exit ${r.status}`)
  console.log(r.stdout.split('\n').filter((l) => /^(>>|> [a-z ]+:)|Found \d|Sending|Timings|ERROR|BUILD|tests per/.test(l)).slice(0, 60).join('\n'))
}
step('compile', ['-q', 'test-compile'])
step('pit', ['test-compile', 'org.pitest:pitest-maven:mutationCoverage', `-DtargetClasses=${classes.flatMap((c) => [c, `${c}$*`]).join(',')}`, `-DtargetTests=${tests}`, '-DfailWhenNoMutations=false', '-Dpitest.mutationThreshold=0', '-Dpitest.maxSurviving=-1'])
const lines = new Map()
let file
for (const l of git('diff', '-U0', 'HEAD^', 'HEAD', '--', 'backend/src/main/java').split('\n')) {
  if (l.startsWith('+++ b/')) lines.set((file = l.slice(6).replace('backend/src/main/java/', '')), new Set())
  const m = /^@@ -\S+ \+(\d+)(?:,(\d+))?/.exec(l)
  if (m) for (let i = 0; i < Number(m[2] ?? 1); i++) lines.get(file)?.add(Number(m[1]) + i)
}
const report = 'backend/target/pit-reports/mutations.xml'
if (!existsSync(report)) process.exit(1)
for (const m of readFileSync(report, 'utf8').matchAll(/<mutation [^>]*status='(\w+)'[^>]*>(.*?)<\/mutation>/gs)) {
  const tag = (t) => new RegExp(`<${t}[^>]*>(.*?)</${t}>`, 's').exec(m[2])?.[1] ?? ''
  const cls = tag('mutatedClass'), line = Number(tag('lineNumber'))
  const path = `${cls.split('.').slice(0, -1).join('/')}/${tag('sourceFile')}`
  console.log(['MUT', m[1], lines.get(path)?.has(line) ? 'changed' : 'other', cls, tag('mutatedMethod'), line, tag('mutator').split('.').pop(), tag('index') || tag('indexes').replace(/<[^>]+>/g, '')].join(' '))
}
