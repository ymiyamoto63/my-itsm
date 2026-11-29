import { readdirSync, readFileSync, statSync } from 'node:fs'
import { join } from 'node:path'

const MATCHING_SHARE = 0.5

export function javaEnums(source) {
  return [...source.matchAll(/\benum\s+(\w+)[^{]*\{([^;}]*)/g)]
    .map((match) => ({
      name: match[1],
      constants: match[2]
        .replace(/\([^)]*\)/g, '')
        .split(',')
        .map((part) => part.trim())
        .filter((part) => /^[A-Z][A-Z0-9_]*$/.test(part)),
    }))
    .filter((found) => found.constants.length > 0)
}

export function frontendLists(source) {
  return [...source.matchAll(/(?:z\.enum\(\[|=\s*\[)([^\]]*)\](?:\s*as const|\))/g)]
    .map((match) => [...match[1].matchAll(/'([^']+)'/g)].map((value) => value[1]))
    .filter((values) => values.length > 0)
}

export function enumProblems(enums, lists) {
  const problems = []
  for (const { file, values } of lists) {
    const listed = new Set(values)
    let best
    let bestShare = 0
    for (const candidate of enums) {
      const shared = candidate.constants.filter((constant) => listed.has(constant)).length
      const share = shared / new Set([...candidate.constants, ...values]).size
      if (share > bestShare) {
        best = candidate
        bestShare = share
      }
    }
    if (best === undefined || bestShare < MATCHING_SHARE) continue
    const missing = best.constants.filter((constant) => !listed.has(constant))
    if (missing.length > 0) {
      problems.push(
        `${file}: the list mirrors the backend enum ${best.name} but lacks ${missing.join(', ')}`,
      )
    }
  }
  return problems
}

export function filesUnder(directory, extensions) {
  return readdirSync(directory).flatMap((name) => {
    const path = join(directory, name)
    if (statSync(path).isDirectory()) return filesUnder(path, extensions)
    return extensions.some((extension) => path.endsWith(extension)) ? [path] : []
  })
}

export function readAll(paths) {
  return paths.map((path) => ({ path, source: readFileSync(path, 'utf8') }))
}
