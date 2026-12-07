import { describe, expect, it } from 'vitest'
import { QueryClient } from '@tanstack/vue-query'
import { createMemoryHistory } from 'vue-router'
import { createAppRouter } from '../router'

const sources = import.meta.glob<string>(['/src/**/*Page.vue', '!/src/**/__tests__/**'], {
  query: '?raw',
  import: 'default',
  eager: true,
})

interface PageComponent {
  __file?: string
}

async function fileOf(component: unknown): Promise<string | undefined> {
  const loaded =
    typeof component === 'function'
      ? (await (component as () => Promise<{ default: PageComponent }>)()).default
      : (component as PageComponent | undefined)
  return Object.keys(sources).find((path) => loaded?.__file?.endsWith(path) === true)
}

const addressedPages = await Promise.all(
  createAppRouter(new QueryClient(), createMemoryHistory())
    .getRoutes()
    .filter((route) => /:\w+(?![?\w])/.test(route.path))
    .map(async (route) => {
      const file = await fileOf(route.components?.default)
      return { path: route.path, file, source: file === undefined ? undefined : sources[file] }
    }),
)

describe('pages addressed by a key or an id', () => {
  it('finds the pages it checks', () => {
    expect(addressedPages.filter((page) => page.source !== undefined).length).toBeGreaterThan(8)
  })

  it('say that what the address names was not found instead of that loading failed', () => {
    const silent = addressedPages
      .filter((page) => page.source?.includes('<QueryState') === true)
      .filter((page) => page.source?.includes(':not-found=') !== true)
      .map((page) => `${page.path}: ${page.file ?? ''}`)

    expect(silent).toEqual([])
  })
})
