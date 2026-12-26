import { readRequirements } from './requirement-sources.mjs'

const { problems, requirements } = readRequirements()
for (const problem of problems) console.error(problem)
console.log(JSON.stringify(Object.fromEntries(requirements.map(({ id, behavior }) => [id, behavior])), null, 2))
process.exit(problems.length > 0 ? 1 : 0)
