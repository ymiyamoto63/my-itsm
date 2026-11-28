import { describe, expect, it } from 'vitest'
import { i18n } from '../i18n'

const sources = Object.entries(
  import.meta.glob<string>(['/src/**/*.{ts,vue}', '!/src/**/__tests__/**'], {
    query: '?raw',
    import: 'default',
    eager: true,
  }),
)

function leafKeys(messages: object, prefix = ''): string[] {
  return Object.entries(messages).flatMap(([key, value]) =>
    typeof value === 'object' && value !== null
      ? leafKeys(value as object, `${prefix}${key}.`)
      : [`${prefix}${key}`],
  )
}

const defined = leafKeys(i18n.global.getLocaleMessage('ja'))
const staticKeys = new Set(
  sources.flatMap(([, source]) => [...source.matchAll(/\bt\(\s*'([^']+)'/g)].map((m) => m[1])),
)
const dynamicPrefixes = new Set(
  sources.flatMap(([, source]) => [...source.matchAll(/\bt\(\s*`([^`$]*)\$\{/g)].map((m) => m[1])),
)

describe('messages', () => {
  it('defines every key the code looks up', () => {
    expect([...staticKeys].filter((key) => key !== undefined && !defined.includes(key))).toEqual([])
  })

  it('compiles every message', () => {
    const broken = defined.filter((key) => {
      try {
        i18n.global.t(key)
        return false
      } catch {
        return true
      }
    })
    expect(broken).toEqual([])
  })

  it('uses every key it defines', () => {
    const used = (key: string) =>
      staticKeys.has(key) ||
      [...dynamicPrefixes].some((prefix) => prefix !== undefined && key.startsWith(prefix))
    expect(defined.filter((key) => !used(key))).toEqual([])
  })
})
