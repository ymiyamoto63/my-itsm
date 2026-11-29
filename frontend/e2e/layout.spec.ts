import { type Locator, type Page } from '@playwright/test'
import { expect, test } from './fixtures'

function wrappedLabels(items: Locator) {
  return items.evaluateAll((elements) =>
    elements
      .filter((item) => {
        const lineHeight = Number.parseFloat(getComputedStyle(item).lineHeight)
        const padding =
          Number.parseFloat(getComputedStyle(item).paddingTop) +
          Number.parseFloat(getComputedStyle(item).paddingBottom)
        return item.getBoundingClientRect().height - padding > lineHeight * 1.5
      })
      .map((item) => item.textContent.trim()),
  )
}

function pageOverflow(page: Page) {
  return page.evaluate(
    () => document.documentElement.scrollWidth - document.documentElement.clientWidth,
  )
}

for (const width of [390, 768, 1024, 1280]) {
  test(`the admin header fits a ${String(width)}px screen without breaking its labels`, async ({
    page,
    signIn,
  }) => {
    await page.setViewportSize({ width, height: 800 })
    await signIn('admin', '/admin/audit-log')
    await expect(page.getByRole('heading', { name: '監査ログ' })).toBeVisible()

    expect(await pageOverflow(page)).toBe(0)
    const wrapped = await wrappedLabels(page.getByRole('banner').locator('a, button'))
    expect(wrapped).toEqual([])
  })

  test(`the project settings tabs fit a ${String(width)}px screen without breaking their labels`, async ({
    page,
    signIn,
  }) => {
    await page.setViewportSize({ width, height: 800 })
    await signIn('admin', '/admin/projects/IT?section=webhooks')
    const tabs = page.getByRole('navigation', { name: 'プロジェクト設定' })
    await expect(tabs.getByRole('link', { name: 'Webhook' })).toBeVisible()

    expect(await pageOverflow(page)).toBe(0)
    expect(await wrappedLabels(tabs.getByRole('link'))).toEqual([])
  })
}
