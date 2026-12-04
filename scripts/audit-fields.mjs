import { readdirSync, readFileSync, statSync } from 'node:fs'
import { join } from 'node:path'

export function recordedFields(source) {
  return [...source.matchAll(/new SettingChange\(\s*"(\w+)"/g)].map((match) => match[1])
}

export function labelledFields(messages) {
  const block = /\bfields: \{\n([\s\S]*?)\n\s*\},/.exec(messages)?.[1] ?? ''
  return [...block.matchAll(/^\s*(\w+):/gm)].map((match) => match[1])
}

export function auditFieldProblems(recorded, labelled) {
  const known = new Set(labelled)
  return [...new Set(recorded)]
    .filter((field) => !known.has(field))
    .map(
      (field) =>
        `the audit log records the field "${field}" but frontend/src/features/analytics/audit-log/messages.ts has no auditLog.fields.${field}`,
    )
}

export function javaSources(directory) {
  return readdirSync(directory).flatMap((name) => {
    const path = join(directory, name)
    if (statSync(path).isDirectory()) return javaSources(path)
    return name.endsWith('.java') ? [readFileSync(path, 'utf8')] : []
  })
}
