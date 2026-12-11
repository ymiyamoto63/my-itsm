import { describe, expect, it } from 'vitest'
import * as classes from '../classes'

const sources = Object.entries(
  import.meta.glob<string>(['/src/**/*.vue'], { query: '?raw', import: 'default', eager: true }),
)

const sizedProperties = ['w', 'h']

function bareSizes(classList: string) {
  return classList
    .split(/\s+/)
    .filter((name) => !name.includes(':'))
    .flatMap((name) => sizedProperties.filter((property) => name.startsWith(`${property}-`)))
}

describe('shared classes', () => {
  it('are not combined with a size utility they already set, which Tailwind would ignore', () => {
    const shared = new Map<string, string>(Object.entries(classes))
    const conflicts = sources.flatMap(([file, source]) =>
      [...source.matchAll(/\[\s*(\w+Class)\s*,\s*'([^']*)'\s*\]/g)].flatMap(([, name, extra]) => {
        const sharedSizes = bareSizes(shared.get(name ?? '') ?? '')
        return bareSizes(extra ?? '')
          .filter((property) => sharedSizes.includes(property))
          .map(
            (property) =>
              `${file}: ${name ?? ''} already sets ${property}-*, so '${extra ?? ''}' has no effect`,
          )
      }),
    )

    expect(conflicts).toEqual([])
  })

  it('give every list table the same header band', () => {
    const styledHeads = sources.flatMap(([file, source]) =>
      [...source.matchAll(/<thead\s+class="[^"]*"/g)].map((match) => `${file}: ${match[0]}`),
    )

    expect(styledHeads).toEqual([])
  })

  it('do not put the faintest text on the sunken background, which falls below the contrast ratio', () => {
    const faint = sources.flatMap(([file, source]) =>
      [...source.matchAll(/class="([^"]*)"/g)]
        .map(([, classList]) => (classList ?? '').split(/\s+/))
        .filter((names) => names.includes('bg-sunken') && names.includes('text-muted'))
        .map((names) => `${file}: ${names.join(' ')}`),
    )

    expect(faint).toEqual([])
  })
})
