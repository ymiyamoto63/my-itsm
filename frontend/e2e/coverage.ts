import { createHash } from 'node:crypto'
import { mkdirSync, writeFileSync } from 'node:fs'
import { join } from 'node:path'
import type { Browser, BrowserContext, Page } from '@playwright/test'

const directory = process.env.E2E_COVERAGE

export async function recordCoverage(
  browser: Browser,
  first: BrowserContext,
  name: string,
  run: () => Promise<void>,
) {
  if (directory === undefined) {
    await run()
    return
  }
  const output = directory
  mkdirSync(output, { recursive: true })
  const running = new Map<Page, Promise<void>>()
  let files = 0

  async function save(pages: Page[]) {
    for (const page of pages) {
      const started = running.get(page)
      if (started === undefined || !running.delete(page) || page.isClosed()) continue
      await started
      const scripts = await page.coverage.stopJSCoverage()
      const kept = scripts.flatMap(({ url, source, functions }) => {
        if (!url.includes('/src/') || !source?.includes('sourceMappingURL=')) return []
        const hash = createHash('sha256').update(source).digest('hex').slice(0, 16)
        writeFileSync(join(output, `${hash}.js`), source)
        return [{ url, source: `${hash}.js`, functions }]
      })
      files += 1
      writeFileSync(join(output, `${name}-${String(files)}.json`), JSON.stringify(kept))
    }
  }
  function watch(context: BrowserContext) {
    const start = (page: Page) => {
      if (!running.has(page)) {
        running.set(page, page.coverage.startJSCoverage({ resetOnNavigation: false }))
      }
    }
    context.pages().forEach(start)
    context.on('page', start)
    const close = context.close.bind(context)
    context.close = async (options) => {
      await save(context.pages())
      await close(options)
    }
  }

  const newContext = browser.newContext.bind(browser)
  watch(first)
  browser.newContext = async (options) => {
    const context = await newContext(options)
    watch(context)
    return context
  }
  try {
    await run()
  } finally {
    browser.newContext = newContext
    await save([...running.keys()])
  }
}
