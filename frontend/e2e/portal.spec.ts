import { expect, test } from './fixtures'

test('a customer submits a request and finds it in their requests', async ({ page, signIn }) => {
  const summary = `経費精算のアカウント ${String(Date.now())}`
  await signIn('customer')

  await page.getByRole('link', { name: /IT ヘルプデスク/ }).click()
  await page.getByRole('link', { name: /アカウントの申請/ }).click()
  await page.getByRole('button', { name: '送信' }).click()
  await expect(page.getByText('入力してください。')).toHaveCount(3)

  await page.getByLabel('要約').fill(summary)
  await page.getByLabel('対象のシステム').selectOption('経費精算')
  await page.getByLabel('申請の理由').fill('来月から出張が増えるため')
  await page.getByRole('button', { name: '送信' }).click()

  await expect(page).toHaveURL(/\/requests\/IT-\d+$/)
  await expect(page.getByRole('status')).toContainText('依頼を受け付けました')
  await expect(page.getByRole('heading', { name: summary })).toBeVisible()
  await expect(page.getByText('サポート待ち')).toBeVisible()
  const key = page.url().split('/').at(-1) ?? ''

  await page.getByRole('link', { name: 'マイリクエスト' }).first().click()
  await expect(page.getByRole('link', { name: new RegExp(`${key}.*${summary}`) })).toBeVisible()
})
