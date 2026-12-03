import { readdirSync, readFileSync, statSync } from 'node:fs'
import { join } from 'node:path'

const BODY_PARAMETER = /\bMultipartFile\b|@RequestBody\s+byte\[\]|\bInputStream\s+\w+\s*(?:,|$)/

export function uploadPaths(source) {
  const prefix = /@RequestMapping\("([^"]*)"\)\s*(?:public\s+)?(?:final\s+)?class\b/.exec(source)?.[1] ?? ''
  return [...source.matchAll(/@(?:Post|Put|Patch)Mapping\(([^)]*)\)\s*[^;{]*?\(([^{;]*?)\)\s*(?:throws[^{]*)?\{/g)]
    .filter((match) => BODY_PARAMETER.test(match[2]))
    .map((match) => prefix + (/"([^"]*)"/.exec(match[1])?.[1] ?? ''))
}

export function nginxLocations(config) {
  return [...config.matchAll(/location\s+(=|~)\s+(\S+)\s*\{([^}]*)\}/g)].map((match) => ({
    exact: match[1] === '=',
    pattern: match[2],
    limited: /\bclient_max_body_size\b/.test(match[3]),
  }))
}

export function uploadProblems(paths, locations) {
  return paths.flatMap((path) => {
    const sample = `/t/tenant${path.replace(/\{[^}]+\}/g, 'x')}`
    const location =
      locations.find((candidate) => candidate.exact && candidate.pattern === sample) ??
      locations.find((candidate) => !candidate.exact && new RegExp(candidate.pattern).test(sample))
    if (location?.limited) return []
    return [
      `${path}: takes a request body larger than nginx allows by default; give it a location with client_max_body_size in frontend/nginx.conf`,
    ]
  })
}

export function javaFilesUnder(directory) {
  return readdirSync(directory).flatMap((name) => {
    const path = join(directory, name)
    if (statSync(path).isDirectory()) return javaFilesUnder(path)
    return name.endsWith('Controller.java') ? [readFileSync(path, 'utf8')] : []
  })
}
