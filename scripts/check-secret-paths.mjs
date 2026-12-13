import { readFileSync } from 'node:fs'
import { NGINX_CONFIGS, secretPathProblems, secretPaths, secretRoutes, sourcesNamed } from './secret-paths.mjs'

const apiPaths = sourcesNamed('backend/src/main/java', 'Controller.java').flatMap(secretPaths)
const pagePaths = sourcesNamed('frontend/src', 'routes.ts').flatMap(secretRoutes)
const configs = Object.fromEntries(NGINX_CONFIGS.map((name) => [name, readFileSync(name, 'utf8')]))
const problems = secretPathProblems([...apiPaths, ...pagePaths], configs)
for (const problem of problems) console.error(problem)
process.exit(problems.length > 0 || apiPaths.length === 0 || pagePaths.length === 0 ? 1 : 0)
