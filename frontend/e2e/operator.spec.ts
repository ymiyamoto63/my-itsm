import { test as plain } from '@playwright/test'
import { expect, outsideTenants, test } from './fixtures'

test('an operator opens a service desk for a new company and pauses it', async ({ page }) => {
  const slug = `e2e-${String(Date.now())}`
  await page.goto(outsideTenants(''))
  await expect(
    page.getByRole('heading', { name: 'サービスデスクの URL を開いてください' }),
  ).toBeVisible()
  await page.getByRole('link', { name: '運営者のサインイン' }).click()
  await page.getByLabel('メールアドレス').fill('operator@example.com')
  await page.getByLabel('パスワード').fill('password')
  await page.getByRole('button', { name: 'サインイン' }).click()
  await expect(page.getByRole('heading', { name: 'テナント', exact: true })).toBeVisible()

  const form = page.getByRole('region', { name: 'テナントを作る' })
  await form.getByLabel('テナントの名前').fill(`株式会社 ${slug}`)
  await form.getByLabel('スラッグ').fill(slug)
  await form.getByLabel('最初の管理者のメールアドレス').fill(`admin@${slug}.example.com`)
  await form.getByLabel('最初の管理者の名前').fill('最初の 管理者')
  await form.getByRole('button', { name: 'テナントを作る' }).click()
  await expect(form.getByRole('status')).toContainText(`テナント「${slug}」を作り`)

  const tenant = page
    .getByRole('list', { name: 'テナント' })
    .getByRole('listitem')
    .filter({ hasText: slug })
  await expect(tenant).toContainText('利用中')
  await expect(tenant).toContainText(`株式会社 ${slug}`)
  await expect(tenant.getByRole('definition').first()).toHaveText('1')

  page.once('dialog', (dialog) => dialog.accept())
  await tenant.getByRole('button', { name: `停止する: ${slug}` }).click()
  await expect(tenant).toContainText('停止中')
  expect((await page.request.get(outsideTenants(`t/${slug}/api/context`))).status()).toBe(404)

  await tenant.getByRole('button', { name: `再開する: ${slug}` }).click()
  await expect(tenant).toContainText('利用中')
  expect((await page.request.get(outsideTenants(`t/${slug}/api/context`))).status()).toBe(200)

  page.once('dialog', (dialog) => dialog.accept())
  await tenant.getByRole('button', { name: `停止する: ${slug}` }).click()
  await tenant.getByRole('button', { name: `削除する: ${slug}` }).click()
  const deletion = tenant.getByRole('form', { name: `「${slug}」を削除する` })
  await expect(deletion.getByRole('button', { name: '完全に削除する' })).toBeDisabled()
  await deletion.getByLabel('確かめるため、スラッグを入れてください').fill(slug)
  await deletion.getByRole('button', { name: '完全に削除する' }).click()
  await expect(page.getByText(`テナント「${slug}」を削除しました。`)).toBeVisible()
  await expect(tenant).toBeHidden()

  await page.getByRole('button', { name: 'サインアウト' }).click()
  await expect(page.getByRole('heading', { name: '運営者のサインイン' })).toBeVisible()
})

test('people of a tenant do not reach the operator console', async ({ page, signIn }) => {
  await signIn('admin', '')
  await page.goto(outsideTenants('operator'))
  await expect(page.getByRole('heading', { name: '運営者のサインイン' })).toBeVisible()
})

plain('an unknown service desk explains that it cannot be opened', async ({ page }) => {
  await page.goto(outsideTenants('t/no-such-desk/'))
  await expect(page.getByRole('heading', { name: 'このサービスデスクは開けません' })).toBeVisible()
})
