export const isScreenFile = (path) => path.startsWith('frontend/src/') && path.endsWith('.vue')
export const isE2eSpec = (path) => path.startsWith('frontend/e2e/') && path.endsWith('.spec.ts')

const kept = (changes) => changes.filter((change) => change.status !== 'D')

export const changedSpecs = (changes) => kept(changes).filter((change) => isE2eSpec(change.path)).map((change) => change.path)

const STYLE_START = '<style'
const STYLE_END = '</style>'

function withoutStyleBlocks(text) {
  const parts = []
  let from = 0
  for (let start = text.indexOf(STYLE_START); start !== -1; start = text.indexOf(STYLE_START, from)) {
    parts.push(text.slice(from, start))
    const end = text.indexOf(STYLE_END, start)
    from = end === -1 ? text.length : end + STYLE_END.length
  }
  parts.push(text.slice(from))
  return parts.join('')
}

const withoutStyling = (text) =>
  withoutStyleBlocks(text)
    .replace(/(\s)class="[^"]*"/g, '$1')
    .replace(/\s+/g, ' ')
    .trim()

export const isStylingOnly = ({ before, after }) => typeof before === 'string' && typeof after === 'string' && withoutStyling(before) === withoutStyling(after)

export function e2eChangeProblems(changes) {
  const screens = kept(changes).filter((change) => isScreenFile(change.path) && !isStylingOnly(change))
  if (screens.length === 0 || changedSpecs(changes).length > 0) return []
  return [
    `画面 (${screens.map((change) => change.path).join(', ')}) の振る舞いを変えたのに E2E (frontend/e2e/*.spec.ts) が変わっていない。変えた振る舞いを確かめる E2E を足すか直し (requirement() を付ける)、node scripts/verify.mjs でその E2E を流してから push する (<style> と静的な class 属性だけの変更は E2E が要らない)`,
  ]
}
