import { readFileSync } from 'node:fs'
import { join } from 'node:path'
import { describe, expect, it } from 'vitest'
import mainTs from '../../main.ts?raw'

const mainCss = readFileSync(join(process.cwd(), 'src/app/main.css'), 'utf8')

const genericFamilies = new Set(['system-ui', 'sans-serif', 'serif', 'monospace'])

function declaredFamilies(): string[] {
  const stack = /--font-sans:\s*([^;]+);/.exec(mainCss)?.[1] ?? ''
  return stack
    .split(',')
    .map((family) => family.trim().replace(/^'|'$/g, ''))
    .filter((family) => !genericFamilies.has(family))
}

function bundledFamilies(): string[] {
  const packages = [...mainTs.matchAll(/^import '(@fontsource[^']*)'$/gm)].map(
    (match) => match[1] ?? '',
  )
  return packages.flatMap((name) => {
    const css = readFileSync(join(process.cwd(), 'node_modules', name, 'index.css'), 'utf8')
    return [...css.matchAll(/font-family:\s*'([^']+)'/g)].map((match) => match[1] ?? '')
  })
}

describe('fonts', () => {
  it('names at least one font that the app ships', () => {
    expect(declaredFamilies().length).toBeGreaterThan(0)
  })

  it('ships every font family named in --font-sans', () => {
    const bundled = new Set(bundledFamilies())
    expect(declaredFamilies().filter((family) => !bundled.has(family))).toEqual([])
  })
})
