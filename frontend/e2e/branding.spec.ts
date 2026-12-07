import AxeBuilder from '@axe-core/playwright'
import type { Page } from '@playwright/test'
import { expect, signOut, test } from './fixtures'

const png = Buffer.from(
  'iVBORw0KGgoAAAANSUhEUgAAAAEAAAABCAYAAAAfFcSJAAAADUlEQVR42mNk+M9QDwADhgGAWjR9awAAAABJRU5ErkJggg==',
  'base64',
)

test('an admin names the service desk and sets its logo', async ({ page, signIn }) => {
  await signIn('admin', 'admin/branding')
  const name = `サンプル IT サービス ${String(Date.now())}`
  const sidebar = page.getByRole('complementary')

  await page.getByLabel('サービスデスクの名前').fill(name)
  await page.getByRole('button', { name: '名前を保存' }).click()
  await expect(page.getByRole('status')).toHaveText('保存しました')
  await expect(sidebar).toContainText(name)

  await page.getByLabel('画像を選ぶ').setInputFiles({
    name: 'logo.png',
    mimeType: 'image/png',
    buffer: png,
  })
  await expect(page.getByRole('img', { name: '今のロゴ' })).toBeVisible()
  await expect(sidebar.getByTestId('service-desk-logo')).toBeVisible()

  await page.getByRole('button', { name: 'ロゴを外す' }).click()
  await expect(page.getByText('ロゴはありません。')).toBeVisible()
  await expect(sidebar.getByTestId('service-desk-logo')).toBeHidden()

  await signOut(page)
  await expect(page.getByText(name)).toBeVisible()
})

const brandColors = ['青', '青緑', '緑', '紫', '赤', '灰', '藍']

test('every brand color keeps the sign-in page and the help center readable', async ({
  page,
  signIn,
}) => {
  await page.setViewportSize({ width: 1280, height: 800 })
  await signIn('admin', 'admin/branding')
  const violations: string[] = []
  for (const color of brandColors) {
    await page.goto('admin/branding')
    await page.getByText(color, { exact: true }).click()
    await expect(page.getByRole('status')).toHaveText('ブランドの色を保存しました')
    await page.goto('')
    await expect(page.locator('[data-test="help-center-hero"]')).toBeVisible()
    violations.push(...(await contrastViolations(page, `${color} /`)))
  }
  await expect(page.locator('html')).not.toHaveAttribute('data-brand')

  await page.goto('admin/branding')
  await page.getByText('青緑', { exact: true }).click()
  await expect(page.locator('html')).toHaveAttribute('data-brand', 'TEAL')
  await signOut(page)
  await expect(page.locator('[data-test="sign-in-brand"]')).toBeVisible()
  await expect(page.locator('html')).toHaveAttribute('data-brand', 'TEAL')
  violations.push(...(await contrastViolations(page, '青緑 /signin')))
  await signIn('admin', 'admin/branding')
  await page.getByText('藍', { exact: true }).click()
  await expect(page.getByRole('status')).toHaveText('ブランドの色を保存しました')

  expect(violations).toEqual([])
})

async function contrastViolations(page: Page, where: string) {
  const results = await new AxeBuilder({ page }).withRules(['color-contrast']).analyze()
  return results.violations.flatMap((violation) =>
    violation.nodes.map((node) => `${where}: ${node.target.join(' ')}`),
  )
}
