import { readFileSync } from 'node:fs'
import { javaFilesUnder, nginxLocations, uploadPaths, uploadProblems } from './upload-limits.mjs'

const paths = javaFilesUnder('backend/src/main/java').flatMap(uploadPaths)
const problems = uploadProblems(paths, nginxLocations(readFileSync('frontend/nginx.conf', 'utf8')))
for (const problem of problems) console.error(problem)
process.exit(problems.length > 0 || paths.length === 0 ? 1 : 0)
