import { describe, expect, it } from 'vitest'

const sources = Object.entries(
  import.meta.glob<string>(['/src/**/*.{ts,vue}', '!/src/**/__tests__/**'], {
    query: '?raw',
    import: 'default',
    eager: true,
  }),
)

const utilities =
  'text|bg|border(?:-[trblxyse])?|divide|ring(?:-offset)?|outline|placeholder|decoration|fill|stroke|accent|caret|from|via|to|shadow'
const tokenized =
  'slate|gray|zinc|neutral|stone|red|amber|emerald|orange|sky|brand|blue|teal|green|violet|rose|indigo|purple|fuchsia|pink|cyan|lime|yellow'
const rawColor = new RegExp(
  `(?<![\\w-])(?:[\\w-]+:)*(?:${utilities})-(?:(?:${tokenized})-\\d+|white|black)(?:\\/\\d+)?(?![\\w-])`,
  'g',
)

describe('color tokens', () => {
  it('name neutral, primary, service, danger, warning, success and info colors by their meaning, not by a palette color', () => {
    const raw = sources.flatMap(([file, source]) =>
      [...source.matchAll(rawColor)].map((match) => `${file}: ${match[0]}`),
    )

    expect(raw).toEqual([])
  })
})
