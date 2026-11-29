import { expect, test } from './fixtures'

for (const width of [390, 768, 1024, 1280]) {
  test(`the admin header fits a ${String(width)}px screen without breaking its labels`, async ({
    page,
    signIn,
  }) => {
    await page.setViewportSize({ width, height: 800 })
    await signIn('admin', '/admin/audit-log')
    await expect(page.getByRole('heading', { name: '監査ログ' })).toBeVisible()

    const overflow = await page.evaluate(
      () => document.documentElement.scrollWidth - document.documentElement.clientWidth,
    )
    expect(overflow).toBe(0)
    const wrapped = await page
      .getByRole('banner')
      .locator('a, button')
      .evaluateAll((items) =>
        items
          .filter((item) => {
            const lineHeight = Number.parseFloat(getComputedStyle(item).lineHeight)
            const padding =
              Number.parseFloat(getComputedStyle(item).paddingTop) +
              Number.parseFloat(getComputedStyle(item).paddingBottom)
            return item.getBoundingClientRect().height - padding > lineHeight * 1.5
          })
          .map((item) => item.textContent.trim()),
      )
    expect(wrapped).toEqual([])
  })
}
