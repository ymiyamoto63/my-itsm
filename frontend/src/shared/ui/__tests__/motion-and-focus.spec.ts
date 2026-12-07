import { readFileSync } from 'node:fs'
import { join } from 'node:path'
import { describe, expect, it } from 'vitest'

const mainCss = readFileSync(join(process.cwd(), 'src/app/main.css'), 'utf8')

const sources = Object.entries(
  import.meta.glob<string>(['/src/**/*.vue', '/src/**/*.ts', '!/src/**/__tests__/**'], {
    query: '?raw',
    import: 'default',
    eager: true,
  }),
)

const builtInAnimations = ['pulse']

describe('motion', () => {
  it('stops animations and transitions for people who ask the OS for less motion', () => {
    const reduced = /@media \(prefers-reduced-motion: reduce\) \{([\s\S]*?)\n\}/.exec(mainCss)?.[1]
    expect(reduced).toMatch(/animation-duration: 0\.01ms !important/)
    expect(reduced).toMatch(/transition-duration: 0\.01ms !important/)
  })

  it('uses only animations that are defined once in the theme', () => {
    const defined = [...mainCss.matchAll(/--animate-([a-z-]+):/g)].map(([, name]) => name)
    const unknown = sources.flatMap(([file, source]) =>
      [...source.matchAll(/\banimate-([a-z-]+)/g)]
        .map(([, name]) => name ?? '')
        .filter((name) => !defined.includes(name) && !builtInAnimations.includes(name))
        .map((name) => `${file}: animate-${name}`),
    )
    expect(unknown).toEqual([])
  })
})

describe('focus', () => {
  it('draws a focus ring for every control that can be reached with the keyboard', () => {
    expect(mainCss).toMatch(/:focus-visible \{\s*outline: 2px solid var\(--color-primary\);/)
  })

  it('replaces the outline it removes with a focus style of its own', () => {
    const bare = sources.flatMap(([file, source]) =>
      [...source.matchAll(/<[a-zA-Z][^>]*\boutline-none\b[^>]*>|'[^'\n]*\boutline-none\b[^'\n]*'/g)]
        .map(([tag]) => tag)
        .filter(
          (tag) =>
            !/\b(focus|focus-visible|data-highlighted):/.test(tag) &&
            !source.includes('focus-within:'),
        )
        .map((tag) => `${file}: ${tag.slice(0, 80)}`),
    )
    expect(bare).toEqual([])
  })
})
