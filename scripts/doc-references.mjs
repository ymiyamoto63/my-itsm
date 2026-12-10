export const HISTORY_DOCS = [/^docs\/roadmap\.md$/, /^docs\/model-review\.md$/, /^docs\/adr\//]

export const NAMES_FROM_OUTSIDE = ['SuppressWarnings']

export const GENERATED_PATHS = [
  'floorplan/index.html',
  'floorplan/db.html',
  'floorplan/public',
  'floorplan/public/index.html',
  'floorplan/public/db.html',
]

const CODE_SPAN = /`([^`\n]+)`/g
const TYPE_NAME = /(?<![\w.*])[A-Z][a-z0-9]+(?:[A-Z][a-z0-9]*)+(?![\w])/g
const REPO_ROOTS = ['backend/', 'frontend/', 'scripts/', 'docs/', 'deploy/', 'floorplan/', '.github/', '.claude/', '.devcontainer/']
const PLACEHOLDER = /[<>*{}$]|\.\.\./

export function vendoredSkills(readme) {
  return [...readme.matchAll(/^\| ([a-z][a-z0-9-]*) \| /gm)].map((match) => match[1])
}

export function isLivingDoc(path, vendored) {
  if (!path.endsWith('.md')) return false
  if (HISTORY_DOCS.some((pattern) => pattern.test(path))) return false
  const skill = path.match(/^\.claude\/skills\/([^/]+)\//)
  if (skill !== null) return !vendored.includes(skill[1])
  return path === 'README.md' || path === 'CLAUDE.md' || path.startsWith('docs/')
}

export function wordsOf(text) {
  return new Set(text.match(/[A-Za-z_]\w*/g) ?? [])
}

export function docReferenceProblems(docs, codeWords, pathExists) {
  const problems = []
  for (const doc of docs) {
    doc.text.split('\n').forEach((line, index) => {
      for (const [, span] of line.matchAll(CODE_SPAN)) {
        for (const [name] of span.matchAll(TYPE_NAME)) {
          if (!codeWords.has(name) && !NAMES_FROM_OUTSIDE.includes(name)) {
            problems.push(`${doc.path}:${index + 1}: \`${name}\` はコードのどこにも無い`)
          }
        }
        const path = span.trim().replace(/[/:]+$/, '')
        if (REPO_ROOTS.some((root) => path.startsWith(root)) && !PLACEHOLDER.test(path) && !/\s/.test(path) && !GENERATED_PATHS.includes(path) && !pathExists(path)) {
          problems.push(`${doc.path}:${index + 1}: \`${path}\` はリポジトリに無い`)
        }
      }
    })
  }
  return problems
}
