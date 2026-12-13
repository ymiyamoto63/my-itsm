import { readdirSync, readFileSync, statSync } from 'node:fs'
import { join } from 'node:path'

export const NGINX_CONFIGS = ['frontend/nginx.conf', 'deploy/nginx-https.conf']

export function secretPaths(source) {
  const prefix = /@RequestMapping\("([^"]*)"\)\s*(?:public\s+)?(?:final\s+)?class\b/.exec(source)?.[1] ?? ''
  return [...source.matchAll(/@(?:Get|Post|Put|Patch|Delete|Request)Mapping\(\s*(?:value\s*=\s*|path\s*=\s*)?"([^"]*)"/g)]
    .map((match) => (match[0].startsWith('@RequestMapping') ? match[1] : prefix + match[1]))
    .filter((path) => /\{(?:secret|token)\}/.test(path))
}

export function secretRoutes(source) {
  return [...source.matchAll(/\bpath:\s*'([^']*)'/g)]
    .map((match) => match[1].replace(/:(\w+)/g, '{$1}'))
    .filter((path) => /\{(?:secret|token)\}/.test(path))
}

export function maskedPatterns(config) {
  const map = /map\s+\$request_uri\s+\$logged_request_uri\s*\{([^}]*)\}/.exec(config)
  if (map === null) return []
  return [...map[1].matchAll(/^\s*~(\S+)\s/gm)].map((match) => match[1])
}

export const logsMasked = (config) => /^\s*access_log\s+\S+\s+masked\s*;/m.test(config)

export function secretPathProblems(paths, configs) {
  return Object.entries(configs).flatMap(([name, config]) => {
    const problems = logsMasked(config)
      ? []
      : [`${name}: write the access log with the masked format (access_log ... masked;) so that secrets in paths stay out of the log`]
    const patterns = maskedPatterns(config)
    for (const path of paths) {
      const sample = path.replace(/\{(?:secret|token)\}/g, 'SECRET-SAMPLE').replace(/\{[^}]+\}/g, 'x')
      const masked = patterns.some((pattern) => new RegExp(pattern).test(sample))
      if (!masked) {
        problems.push(`${name}: ${path} carries a secret in its path; add it to the map $request_uri $logged_request_uri so that the log shows *** instead`)
      }
    }
    return problems
  })
}

export function sourcesNamed(directory, ending) {
  return readdirSync(directory).flatMap((name) => {
    const path = join(directory, name)
    if (statSync(path).isDirectory()) return sourcesNamed(path, ending)
    return name.endsWith(ending) ? [readFileSync(path, 'utf8')] : []
  })
}
