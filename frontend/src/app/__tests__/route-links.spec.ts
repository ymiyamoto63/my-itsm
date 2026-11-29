import { describe, expect, it } from 'vitest'
import { QueryClient } from '@tanstack/vue-query'
import { createMemoryHistory } from 'vue-router'
import { createAppRouter } from '../router'

const sources = Object.entries(
  import.meta.glob<string>(['/src/**/*.{ts,vue}', '!/src/**/__tests__/**'], {
    query: '?raw',
    import: 'default',
    eager: true,
  }),
)

const routes = createAppRouter(new QueryClient(), createMemoryHistory()).getRoutes()

function paramsOf(path: string) {
  return [...path.matchAll(/:(\w+)/g)].map((match) => match[1])
}

const links = sources.flatMap(([file, source]) =>
  [...source.matchAll(/name:\s*'([\w-]+)',\s*params:\s*\{([^}]*)\}/g)].map((match) => ({
    file,
    name: match[1] ?? '',
    params: (match[2] ?? '')
      .split(',')
      .map((entry) => /^\s*(\w+)\s*(?::|$)/.exec(entry)?.[1])
      .filter((param): param is string => param !== undefined),
  })),
)

describe('route links', () => {
  it('finds the links it checks', () => {
    expect(links.length).toBeGreaterThan(10)
  })

  it('names routes that exist and passes only the params their paths declare', () => {
    const wrong = links.flatMap((link) => {
      const route = routes.find((candidate) => candidate.name === link.name)
      if (route === undefined) return [`${link.file}: no route named ${link.name}`]
      const declared = paramsOf(route.path)
      return link.params
        .filter((param) => !declared.includes(param))
        .map((param) => `${link.file}: ${link.name} has no param ${param}`)
    })

    expect(wrong).toEqual([])
  })
})
