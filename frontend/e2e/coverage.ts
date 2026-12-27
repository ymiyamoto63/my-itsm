import { createHash } from 'node:crypto'
import { mkdirSync, writeFileSync } from 'node:fs'
import { join } from 'node:path'
import type { Browser, BrowserContext, CDPSession, Page } from '@playwright/test'

const directory = process.env.E2E_COVERAGE

const sources = new Map<string, Promise<string>>()

async function keepSource(url: string, output: string) {
  const source = await (await fetch(url)).text()
  const file = `${createHash('sha256').update(source).digest('hex').slice(0, 16)}.js`
  writeFileSync(join(output, file), source)
  return file
}

async function startRecording(page: Page) {
  const session = await page.context().newCDPSession(page)
  // external: V8 drops the counts of functions it has discarded, unless a debugger is attached
  await session.send('Debugger.enable')
  await session.send('Debugger.setSkipAllPauses', { skip: true })
  await session.send('Profiler.enable')
  await session.send('Profiler.startPreciseCoverage', { callCount: true, detailed: true })
  return session
}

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
  const sessions = new Map<Page, Promise<CDPSession>>()
  let files = 0

  async function save(page: Page) {
    const session = await sessions.get(page)
    if (session === undefined || page.isClosed() || page.url() === 'about:blank') return
    const { result } = await session.send('Profiler.takePreciseCoverage')
    const kept = await Promise.all(
      result
        .filter(({ url }) => /\/src\/[^?]+\.(ts|vue)(\?t=\d+)?$/.test(url))
        .map(async ({ url, functions }) => {
          const source = sources.get(url) ?? keepSource(url, output)
          sources.set(url, source)
          return { url, source: await source, functions }
        }),
    )
    files += 1
    writeFileSync(join(output, `${name}-${String(files)}.json`), JSON.stringify(kept))
  }
  // external: Chromium forgets what a page ran once it loads another document
  function record(page: Page) {
    if (sessions.has(page)) return
    sessions.set(page, startRecording(page))
    const goto = page.goto.bind(page)
    const reload = page.reload.bind(page)
    const close = page.close.bind(page)
    page.goto = async (...options) => {
      await save(page)
      return goto(...options)
    }
    page.reload = async (...options) => {
      await save(page)
      return reload(...options)
    }
    page.close = async (...options) => {
      await save(page)
      await close(...options)
    }
  }
  function watch(context: BrowserContext) {
    context.pages().forEach(record)
    context.on('page', record)
    const close = context.close.bind(context)
    context.close = async (options) => {
      for (const page of context.pages()) await save(page)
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
    for (const page of sessions.keys()) await save(page)
  }
}
