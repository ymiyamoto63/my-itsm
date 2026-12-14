import { basename, extname } from 'node:path'

export const ALLOWED_PREFIXES = ['external:', 'why:']

const C_STYLE = new Set(['.java', '.ts', '.mts', '.js', '.mjs', '.cjs', '.json', '.css'])
const WITH_REGEX_LITERALS = new Set(['.ts', '.mts', '.js', '.mjs', '.cjs', '.vue'])
const REGEX_CAN_START_AFTER = /(?:^|[(,=:[!&|?{};+\-*%<>~^]|\b(?:return|typeof|case|of|in|await|yield))$/
const HASH = new Set(['.properties', '.yaml', '.yml', '.conf', '.sh', '.config', '.example'])
const HASH_NAMES = new Set(['Dockerfile', '.gitignore', '.ignore', '.dockerignore', '.prettierignore', '.gitattributes', '.editorconfig', '.npmrc'])
const MARKUP = new Set(['.vue', '.html', '.xml'])
const SQL = new Set(['.sql'])
const ALLOY = new Set(['.als'])
const IGNORED = new Set(['.md', '.ico'])
const IGNORED_NAMES = new Set(['.node-version'])

function regexLiteralEnd(source, start) {
  if (!REGEX_CAN_START_AFTER.test(source.slice(Math.max(0, start - 10), start).trimEnd())) return -1
  let inClass = false
  for (let j = start + 1; j < source.length && source[j] !== '\n'; j += 1) {
    if (source[j] === '\\') j += 1
    else if (source[j] === '[') inClass = true
    else if (source[j] === ']') inClass = false
    else if (source[j] === '/' && !inClass) return j + 1
  }
  return -1
}

function cStyleComments(source, regexLiterals) {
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
    } else if (c === '/' && regexLiterals && regexLiteralEnd(source, i) > 0) {
      i = regexLiteralEnd(source, i)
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

function alloyComments(source) {
  const found = []
  const blocks = source.replace(/\/\*[\s\S]*?\*\//g, (block, offset) => {
    found.push({ line: countLines(source, 0, offset) + 1, text: block.slice(2, -2), multiline: block.includes('\n') })
    return block.replace(/[^\n]/g, ' ')
  })
  blocks.split('\n').forEach((text, index) => {
    const start = text.search(/--|\/\//)
    if (start >= 0) found.push({ line: index + 1, text: text.slice(start + 2) })
  })
  return found.sort((a, b) => a.line - b.line)
}

function markupComments(source) {
  return [...source.matchAll(/<!--([\s\S]*?)-->/g)].map((match) => ({
    line: countLines(source, 0, match.index) + 1,
    text: match[1],
    multiline: match[1].includes('\n'),
  }))
}

export function commentsOf(path, source) {
  const ext = extname(path)
  const name = basename(path)
  if (HASH_NAMES.has(name)) return lineComments(source, '#')
  if (IGNORED_NAMES.has(name)) return []
  if (IGNORED.has(ext)) return []
  if (C_STYLE.has(ext)) return cStyleComments(source, WITH_REGEX_LITERALS.has(ext))
  if (HASH.has(ext)) return lineComments(source, '#')
  if (SQL.has(ext)) return lineComments(source, '--')
  if (ALLOY.has(ext)) return alloyComments(source)
  if (MARKUP.has(ext)) {
    return ext === '.vue' ? [...markupComments(source), ...cStyleComments(scriptsOf(source), true)] : markupComments(source)
  }
  return null
}

function scriptsOf(vueSource) {
  return vueSource.replace(/<template>[\s\S]*<\/template>/, (template) => template.replace(/[^\n]/g, ' '))
}

export function isAllowed(path, comment, source) {
  const text = comment.text.trim()
  if (comment.multiline) return false
  if (ALLOWED_PREFIXES.some((prefix) => text.startsWith(prefix))) return true
  if (comment.text.startsWith('/ <reference')) return true
  if (comment.line === 1 && source.startsWith('#!')) return true
  if (comment.line === 1 && basename(path) === 'Dockerfile' && text.startsWith('syntax=')) return true
  return false
}
