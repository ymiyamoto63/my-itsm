import { execFileSync } from 'node:child_process'
import { existsSync, readFileSync } from 'node:fs'
import { basename, extname } from 'node:path'

const ALLOWED_PREFIX = 'external:'
const VENDORED_DIRECTORIES = ['.claude']
const VENDORED_NAMES = new Set(['mvnw', 'mvnw.cmd', 'package-lock.json'])
const APPLIED_MIGRATIONS_THAT_CANNOT_CHANGE = new Set(['backend/src/main/resources/db/migration/V1__init.sql'])

const C_STYLE = new Set(['.java', '.ts', '.mts', '.js', '.mjs', '.cjs', '.json', '.css'])
const HASH = new Set(['.properties', '.yaml', '.yml', '.conf', '.sh', '.config', '.example'])
const HASH_NAMES = new Set(['Dockerfile', '.gitignore', '.dockerignore', '.prettierignore', '.gitattributes', '.editorconfig', '.npmrc'])
const MARKUP = new Set(['.vue', '.html', '.xml'])
const SQL = new Set(['.sql'])
const IGNORED = new Set(['.md', '.ico'])
const IGNORED_NAMES = new Set(['.node-version'])

function cStyleComments(source) {
  const found = []
  let i = 0
  let line = 1
  while (i < source.length) {
    const c = source[i]
    if (c === '\n') {
      line += 1
      i += 1
    } else if (source.startsWith('"""', i)) {
      const end = source.indexOf('"""', i + 3)
      const stop = end < 0 ? source.length : end + 3
      line += countLines(source, i, stop)
      i = stop
    } else if (c === '"' || c === "'" || c === '`') {
      let j = i + 1
      while (j < source.length && source[j] !== c && !(c !== '`' && source[j] === '\n')) {
        j += source[j] === '\\' ? 2 : 1
      }
      line += countLines(source, i, j)
      i = j + 1
    } else if (source.startsWith('//', i)) {
      const end = source.indexOf('\n', i)
      found.push({ line, text: source.slice(i + 2, end < 0 ? undefined : end) })
      i = end < 0 ? source.length : end
    } else if (source.startsWith('/*', i)) {
      const end = source.indexOf('*/', i + 2)
      const stop = end < 0 ? source.length : end + 2
      found.push({ line, text: source.slice(i + 2, stop - 2), multiline: source.slice(i, stop).includes('\n') })
      line += countLines(source, i, stop)
      i = stop
    } else {
      i += 1
    }
  }
  return found
}

function countLines(source, from, to) {
  let n = 0
  for (let k = from; k < to; k += 1) if (source[k] === '\n') n += 1
  return n
}

function lineComments(source, marker) {
  return source.split('\n').flatMap((text, index) => {
    const trimmed = text.trimStart()
    return trimmed.startsWith(marker) ? [{ line: index + 1, text: trimmed.slice(marker.length) }] : []
  })
}

function markupComments(source) {
  return [...source.matchAll(/<!--([\s\S]*?)-->/g)].map((match) => ({
    line: countLines(source, 0, match.index) + 1,
    text: match[1],
    multiline: match[1].includes('\n'),
  }))
}

function commentsOf(path, source) {
  const ext = extname(path)
  const name = basename(path)
  if (HASH_NAMES.has(name)) return lineComments(source, '#')
  if (IGNORED_NAMES.has(name)) return []
  if (IGNORED.has(ext)) return []
  if (C_STYLE.has(ext)) return cStyleComments(source)
  if (HASH.has(ext)) return lineComments(source, '#')
  if (SQL.has(ext)) return lineComments(source, '--')
  if (MARKUP.has(ext)) {
    return ext === '.vue' ? [...markupComments(source), ...cStyleComments(scriptsOf(source))] : markupComments(source)
  }
  return null
}

function scriptsOf(vueSource) {
  return vueSource.replace(/<template>[\s\S]*<\/template>/, (template) => template.replace(/[^\n]/g, ' '))
}

function isAllowed(path, comment, source) {
  const text = comment.text.trim()
  if (comment.multiline) return false
  if (text.startsWith(ALLOWED_PREFIX)) return true
  if (comment.text.startsWith('/ <reference')) return true
  if (comment.line === 1 && source.startsWith('#!')) return true
  if (comment.line === 1 && basename(path) === 'Dockerfile' && text.startsWith('syntax=')) return true
  return false
}

const files = execFileSync('git', ['ls-files', '-z', '--cached', '--others', '--exclude-standard'], { encoding: 'utf8' })
  .split('\0')
  .filter((path) => path !== '' && existsSync(path))
const problems = []
const unknown = []
for (const path of files) {
  const vendored = VENDORED_DIRECTORIES.some((dir) => path.startsWith(`${dir}/`)) || VENDORED_NAMES.has(basename(path))
  if (vendored || APPLIED_MIGRATIONS_THAT_CANNOT_CHANGE.has(path)) continue
  const source = readFileSync(path, 'utf8')
  const comments = commentsOf(path, source)
  if (comments === null) {
    unknown.push(path)
    continue
  }
  for (const comment of comments) {
    if (!isAllowed(path, comment, source)) problems.push(`${path}:${comment.line}: ${comment.text.trim().split('\n')[0]}`)
  }
}

for (const path of unknown) console.error(`${path}: no comment syntax is known for this file type; add it to scripts/check-no-comments.mjs`)
for (const problem of problems) console.error(problem)
if (problems.length > 0) {
  console.error(
    `\n${problems.length} comment(s) found. Express the intent with names, types and tests instead. ` +
      `A one-line comment about an outside fact the code cannot show (such as a library bug) must start with "${ALLOWED_PREFIX}".`,
  )
}
process.exit(problems.length > 0 || unknown.length > 0 ? 1 : 0)
