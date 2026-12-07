export const MODEL_REVIEW = 'docs/model-review.md'
export const REVIEW_ITEMS = ['変えたもの', '重複した概念', '不要な実体', '複雑さ', '用語']

const MIGRATION = /^backend\/src\/main\/resources\/db\/migration\/(V\d+)__[^/]+\.sql$/
const DOMAIN_TYPE = /^backend\/src\/main\/java\/.+\/domain\/(?:.+\/)?(\w+)\.java$/

function withoutLiterals(source) {
  return source
    .replace(/"""[\s\S]*?"""/g, '""')
    .replace(/"(?:\\.|[^"\\\n])*"/g, '""')
    .replace(/'(?:\\.|[^'\\\n])+'/g, "''")
}

function readUntil(text, start, stops) {
  let depth = 0
  for (let index = start; index < text.length; index++) {
    const char = text[index]
    if (depth === 0 && stops.includes(char)) return { body: text.slice(start, index), end: index }
    if ('({['.includes(char)) depth++
    if (')}]'.includes(char)) depth--
    if (depth < 0) return { body: text.slice(start, index), end: index }
  }
  return { body: text.slice(start), end: text.length }
}

const squeeze = (text) => text.replace(/\s+/g, ' ').trim()

function enumConstants(text, open) {
  const { body } = readUntil(text, open + 1, [';', '}'])
  const items = []
  let depth = 0
  let current = ''
  for (const char of body) {
    if ('({['.includes(char)) depth++
    if (')}]'.includes(char)) depth--
    if (char === ',' && depth === 0) {
      items.push(current)
      current = ''
    } else {
      current += char
    }
  }
  items.push(current)
  return items.map((item) => /^\s*([A-Z_][A-Z0-9_]*)/.exec(item)?.[1]).filter(Boolean)
}

export function modelShape(source) {
  const text = withoutLiterals(source)
  const shape = []
  for (const match of text.matchAll(/\b(class|interface|record|enum)\s+\w+/g)) {
    const { body, end } = readUntil(text, match.index, ['{'])
    shape.push(squeeze(body))
    if (match[1] === 'enum') shape.push(`  ${enumConstants(text, end).join(', ')}`)
  }
  for (const field of text.matchAll(/^\s*((?:(?:private|protected|public|final|transient|volatile)\s+)+)([\w.<>?,\s[\]]+?\s+\w+)\s*(?:=[^;]*)?;/gm)) {
    if (!/\bstatic\b/.test(field[0])) shape.push(`  ${squeeze(field[1])} ${squeeze(field[2])}`)
  }
  return shape.join('\n')
}

export function modelChanges(changes, contentAt) {
  const changed = []
  for (const [status, before, after = before] of changes) {
    const migration = MIGRATION.exec(after)
    if (migration && /^[AR]/.test(status)) changed.push(migration[1])
    const beforeType = DOMAIN_TYPE.exec(before)?.[1]
    const afterType = DOMAIN_TYPE.exec(after)?.[1]
    if (status === 'A' && afterType) changed.push(afterType)
    if (status === 'D' && beforeType) changed.push(beforeType)
    if (/^[MR]/.test(status) && (beforeType || afterType)) {
      const shapeBefore = beforeType ? modelShape(contentAt('before', before)) : ''
      const shapeAfter = afterType ? modelShape(contentAt('after', after)) : ''
      if (shapeBefore !== shapeAfter || beforeType !== afterType) {
        changed.push(...new Set([beforeType, afterType].filter(Boolean)))
      }
    }
  }
  return [...new Set(changed)]
}

export function reviewEntries(log) {
  const entries = new Map()
  let heading = null
  for (const line of log.split('\n')) {
    const match = /^## (.+?)\s*$/.exec(line)
    if (match) {
      heading = match[1]
      entries.set(heading, '')
    } else if (heading !== null) {
      entries.set(heading, `${entries.get(heading)}${line}\n`)
    }
  }
  return entries
}

export function modelReviewProblems(changed, logBefore, logAfter) {
  const before = reviewEntries(logBefore)
  const after = reviewEntries(logAfter)
  const removed = [...before.keys()]
    .filter((heading) => !after.has(heading))
    .map((heading) => `${MODEL_REVIEW} lost the entry "${heading}": keep every past entry (a merge may have dropped it)`)
  if (changed.length === 0) return removed
  const added = [...after].filter(([heading]) => !before.has(heading))
  if (added.length === 0) {
    return [
      ...removed,
      `the model changes (${changed.join(', ')}), but ${MODEL_REVIEW} has no new entry: review the whole model (the model-review skill) and record it`,
    ]
  }
  const text = added.map(([heading, body]) => `${heading}\n${body}`).join('\n')
  const problems = [...removed]
  for (const item of REVIEW_ITEMS) {
    if (!new RegExp(`^- ${item}: *\\S`, 'm').test(text)) {
      problems.push(`the new entry in ${MODEL_REVIEW} has no "- ${item}: ..." line: record what the review found about it`)
    }
  }
  for (const name of changed) {
    if (!new RegExp(`\\b${name}\\b`).test(text)) {
      problems.push(`the new entry in ${MODEL_REVIEW} does not name ${name}, which this change adds, removes or reshapes`)
    }
  }
  return problems
}
