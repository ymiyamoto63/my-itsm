import { expect, test } from './fixtures'

test('a customer submits a request and finds it in their requests', async ({ page, signIn }) => {
  const summary = `ログ検索のアカウント ${String(Date.now())}`
  await signIn('customer')

  await page.getByRole('link', { name: /ネットワーク/ }).click()
  await page.getByRole('link', { name: /アカウントの申請/ }).click()
  await page.getByRole('button', { name: '送信' }).click()
  await expect(page.getByText('入力してください。')).toHaveCount(3)

  await page.getByLabel('要約').fill(summary)
  await page.getByLabel('対象のシステム').selectOption('ログ検索')
  await page.getByLabel('申請の理由').fill('来月から夜間の監視当番に入るため')
  await page.getByRole('button', { name: '送信' }).click()

  await expect(page).toHaveURL(/\/requests\/NET-\d+$/)
  await expect(page.getByRole('status').filter({ hasText: '依頼を受け付けました' })).toBeVisible()
  await expect(page.getByRole('heading', { name: summary })).toBeVisible()
  await expect(page.getByText('サポート待ち')).toBeVisible()
  const key = page.url().split('/').at(-1) ?? ''

  await page.getByRole('link', { name: '依頼の状況' }).first().click()
  await expect(page.getByRole('link', { name: new RegExp(`${key}.*${summary}`) })).toBeVisible()
})
