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

function templateRoot(source: string) {
  return /<template>\s*<(\w+)/.exec(source)?.[1]
}

const signedInPages = await Promise.all(
  createAppRouter(new QueryClient(), createMemoryHistory())
    .getRoutes()
    .filter((route) => route.meta.public !== true)
    .map(async (route) => ({ path: route.path, file: await fileOf(route.components?.default) })),
)

describe('pages for signed-in people', () => {
  it('finds the pages it checks', () => {
    expect(signedInPages.filter((page) => page.file !== undefined).length).toBeGreaterThan(30)
  })

  it('are laid out by AppPage, so that width, title and actions sit in the same place', () => {
    const others = signedInPages
      .filter((page) => page.file !== undefined)
      .filter((page) => templateRoot(sources[page.file ?? ''] ?? '') !== 'AppPage')
      .map((page) => `${page.path}: ${page.file ?? ''}`)

    expect(others).toEqual([])
  })

  it('name the browser tab, by a visible title or a heading', () => {
    const unnamed = signedInPages
      .filter((page) => page.file !== undefined)
      .filter((page) => {
        const opening = /<AppPage\b[^>]*>/.exec(sources[page.file ?? ''] ?? '')?.[0] ?? ''
        return !/\s:?(title|heading)=/.test(opening)
      })
      .map((page) => `${page.path}: ${page.file ?? ''}`)

    expect(unnamed).toEqual([])
  })
})
