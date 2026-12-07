import { describe, expect, it } from 'vitest'

const sources = import.meta.glob<string>(['/src/**/*.vue', '/src/features/**/index.ts'], {
  query: '?raw',
  import: 'default',
  eager: true,
})

function resolve(from: string, specifier: string): string | undefined {
  const directory = from.slice(0, from.lastIndexOf('/'))
  const path = specifier.startsWith('@/')
    ? `/src/${specifier.slice(2)}`
    : `${directory}/${specifier.replace(/^\.\//, '')}`
  if (path.endsWith('.vue')) return path
  return `${path}/index.ts`
}

function componentsUsedBy(file: string): string[] {
  const source = sources[file] ?? ''
  return [...source.matchAll(/import\s+(?:(\w+)|\{([^}]*)\})\s+from\s+'([^']+)'/g)].flatMap(
    ([, single, named, specifier]) => {
      const target = resolve(file, specifier ?? '')
      if (target === undefined || sources[target] === undefined) return []
      if (target.endsWith('.vue')) return single === undefined ? [] : [target]
      const index = sources[target] ?? ''
      return (named ?? '')
        .split(',')
        .map((name) => name.trim())
        .flatMap((name) => {
          const exported = new RegExp(`default as ${name} \\} from '(\\./[^']+\\.vue)'`).exec(index)
          return exported?.[1] === undefined ? [] : [resolve(target, exported[1]) ?? '']
        })
    },
  )
}

function shownOnTheRequestPage(): string[] {
  const seen = new Set<string>()
  const pending = ['/src/features/service-desk/queue/QueueRequestPage.vue']
  while (pending.length > 0) {
    const file = pending.pop() ?? ''
    if (seen.has(file) || file.startsWith('/src/shared/')) continue
    seen.add(file)
    pending.push(...componentsUsedBy(file))
  }
  return [...seen]
}

describe('fields on the request page', () => {
  it('finds the cards of the right rail', () => {
    const files = shownOnTheRequestPage()
    expect(files).toContain('/src/features/service-desk/queue/RequestControls.vue')
    expect(files).toContain('/src/features/service-desk/task/TasksCard.vue')
    expect(files).toContain('/src/features/service-desk/staff-field/StaffFieldCard.vue')
  })

  it('save a choice with the shared choice field, not a native select', () => {
    const offenders = shownOnTheRequestPage().filter((file) =>
      [...(sources[file] ?? '').matchAll(/<select\b[^>]*>/g)].some(([tag]) =>
        tag.includes('@change'),
      ),
    )
    expect(offenders).toEqual([])
  })
})
