import { describe, expect, it } from 'vitest'

const sources = Object.entries(
  import.meta.glob<string>(['/src/**/*.{ts,vue}', '!/src/**/__tests__/**'], {
    query: '?raw',
    import: 'default',
    eager: true,
  }),
)

const composables = new Map(
  sources
    .filter(([file]) => file.endsWith('.ts'))
    .flatMap(([, source]) => source.split(/\n(?=export |function |const )/))
    .map((declaration) => [
      /^(?:export )?(?:function|const) (use\w+)/.exec(declaration)?.[1],
      declaration,
    ])
    .filter((entry): entry is [string, string] => entry[0] !== undefined),
)

function callsAny(body: string, names: Set<string>) {
  return [...names].some((name) => new RegExp(`\\b${name}\\(`).test(body))
}

function mutationComposables(): Set<string> {
  const found = new Set<string>()
  let grew = true
  while (grew) {
    grew = false
    for (const [name, body] of composables) {
      if (found.has(name)) continue
      if (body.includes('useMutation(') || callsAny(body, found)) {
        found.add(name)
        grew = true
      }
    }
  }
  return found
}

const mutations = mutationComposables()

function argumentsOf(source: string, open: number): string {
  let depth = 0
  for (let index = open; index < source.length; index++) {
    if (source[index] === '(') depth++
    if (source[index] === ')' && --depth === 0) return source.slice(open, index)
  }
  return source.slice(open)
}

function handlesFailure(source: string, variable: string): boolean {
  if (new RegExp(`\\b${variable}\\.(error|isError)\\b`).test(source)) return true
  const calls = [...source.matchAll(new RegExp(`\\b${variable}\\.mutate(?:Async)?\\(`, 'g'))]
  return (
    calls.length > 0 &&
    calls.every((call) => argumentsOf(source, call.index + call[0].length - 1).includes('onError'))
  )
}

const uses = sources
  .filter(([file]) => file.endsWith('.vue'))
  .flatMap(([file, source]) =>
    [...source.matchAll(/const ([\w{}, ]+?) = (use\w+)\(/g)]
      .filter((match) => mutations.has(match[2] ?? ''))
      .map((match) => ({ file, source, variable: match[1] ?? '', composable: match[2] ?? '' })),
  )

describe('mutation failures', () => {
  it('finds the mutations it checks', () => {
    expect(mutations.size).toBeGreaterThan(50)
    expect(uses.length).toBeGreaterThan(50)
  })

  it('tells the user when a change fails', () => {
    const silent = uses
      .filter((use) => !/^\w+$/.test(use.variable) || !handlesFailure(use.source, use.variable))
      .map((use) => `${use.file}: ${use.variable} = ${use.composable}()`)

    expect(silent).toEqual([])
  })
})
