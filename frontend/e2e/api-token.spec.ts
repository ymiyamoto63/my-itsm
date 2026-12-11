import { request } from '@playwright/test'
import { confirmIn, expect, openAccount, statusMessage, test } from './fixtures'

test('a user issues an API token, calls the API with it, and revokes it', async ({
  page,
  browser,
  baseURL,
  signIn,
}) => {
  const stamp = String(Date.now())
  await signIn('admin', 'admin/users')
  await page.getByLabel('メールアドレス', { exact: true }).fill(`token.${stamp}@example.com`)
  await page.getByLabel('表示名', { exact: true }).fill(`連携 ${stamp}`)
  await page.getByRole('button', { name: '招待する' }).click()
  const link = await page.getByLabel('招待のリンク').inputValue()

  const context = await browser.newContext()
  const user = await context.newPage()
  await user.goto(new URL(link).pathname)
  await user.getByLabel('新しいパスワード').fill('token password')
  await user.getByLabel('もう一度入力').fill('token password')
  await user.getByRole('button', { name: 'パスワードを決めてログイン' }).click()
  await openAccount(user)
  await user.getByText('ほかのツールとの連携 (API トークン)').click()

  const panel = user.getByRole('region', { name: 'API トークン' })
  await expect(panel.getByText('まだトークンはありません。')).toBeVisible()
  await panel.getByLabel('トークンの名前').fill('監視ツール')
  await panel.getByLabel('有効期間').selectOption({ label: '30 日' })
  await panel.getByRole('button', { name: 'トークンを作る' }).click()
  await expect(statusMessage(panel)).toContainText('トークン「監視ツール」を作りました。')
  const secret = await panel.getByLabel('API トークン', { exact: true }).inputValue()
  expect(secret).toMatch(/^mitsm_/)
  await expect(panel.getByText('まだ使われていません')).toBeVisible()
  await expect(panel.getByText(/まで有効/)).toBeVisible()

  const api = await request.newContext({
    baseURL,
    extraHTTPHeaders: { Authorization: `Bearer ${secret}` },
  })
  expect((await api.get('api/requests/mine')).status()).toBe(200)

  await user.reload()
  await expect(panel.getByText(/最後に使った日時:/)).toBeVisible()

  await panel.getByRole('button', { name: '取り消す: 監視ツール' }).click()
  await confirmIn(user, '取り消す')
  await expect(panel.getByText('まだトークンはありません。')).toBeVisible()
  expect((await api.get('api/requests/mine')).status()).toBe(401)

  await api.dispose()
  await context.close()
})
