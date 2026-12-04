import { readFileSync } from 'node:fs'
import { auditFieldProblems, javaSources, labelledFields, recordedFields } from './audit-fields.mjs'

const recorded = javaSources('backend/src/main/java').flatMap(recordedFields)
const labelled = labelledFields(readFileSync('frontend/src/features/analytics/audit-log/messages.ts', 'utf8'))
const problems = auditFieldProblems(recorded, labelled)
for (const problem of problems) console.error(problem)
process.exit(problems.length > 0 || recorded.length === 0 || labelled.length === 0 ? 1 : 0)
