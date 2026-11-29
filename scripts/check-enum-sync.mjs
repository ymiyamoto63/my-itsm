import { enumProblems, filesUnder, frontendLists, javaEnums, readAll } from './enum-sync.mjs'

const enums = readAll(filesUnder('backend/src/main/java', ['.java'])).flatMap(({ path, source }) =>
  javaEnums(source).map((found) => ({ ...found, file: path })),
)
const lists = readAll(filesUnder('frontend/src', ['.ts', '.vue'])).flatMap(({ path, source }) =>
  frontendLists(source).map((values) => ({ file: path, values })),
)

const problems = enumProblems(enums, lists)
for (const problem of problems) console.error(problem)
process.exit(problems.length > 0 ? 1 : 0)
