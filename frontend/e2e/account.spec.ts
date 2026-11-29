import { type Browser, type Page } from '@playwright/test'
import { expect, test } from './fixtures'

async function inviteCustomer(page: Page, browser: Browser, email: string, name: string) {
  await page.getByLabel('メールアドレス', { exact: true }).fill(email)
  await page.getByLabel('表示名', { exact: true }).fill(name)
  await page.getByRole('button', { name: '招待する' }).click()
  const link = await page.getByLabel('招待のリンク').inputValue()
  const context = await browser.newContext()
  const invited = await context.newPage()
  await invited.goto(new URL(link).pathname)
  await invited.getByLabel('新しいパスワード').fill('first password')
  await invited.getByLabel('もう一度入力').fill('first password')
  await invited.getByRole('button', { name: 'パスワードを決めてサインイン' }).click()
  await expect(invited.getByRole('button', { name: 'ログアウト' })).toBeVisible()
  return { context, invited }
}

test('a user renames themselves, changes the password, and can ask for a reset link', async ({
  page,
  browser,
  signIn,
}) => {
  const stamp = String(Date.now())
  const email = `account.${stamp}@example.com`
  await signIn('admin', '/admin/users')
  const { context, invited } = await inviteCustomer(page, browser, email, `顧客 ${stamp}`)

  await invited.getByRole('link', { name: `顧客 ${stamp} のアカウント` }).click()
  await expect(invited.getByRole('heading', { name: 'アカウント' })).toBeVisible()
  await invited.getByLabel('表示名').fill(`改名 ${stamp}`)
  await invited.getByRole('button', { name: '表示名を保存' }).click()
  await expect(invited.getByRole('status')).toHaveText('表示名を保存しました。')
  await expect(invited.getByRole('link', { name: `改名 ${stamp} のアカウント` })).toBeVisible()

  await invited.getByLabel('今のパスワード').fill('wrong password')
  await invited.getByLabel('新しいパスワード').fill('second password')
  await invited.getByLabel('もう一度入力').fill('second password')
  await invited.getByRole('button', { name: 'パスワードを変更' }).click()
  await expect(invited.getByRole('alert')).toHaveText('今のパスワードが正しくありません。')
  await invited.getByLabel('今のパスワード').fill('first password')
  await invited.getByRole('button', { name: 'パスワードを変更' }).click()
  await expect(invited.getByText('パスワードを変更しました。')).toBeVisible()

  await invited.getByRole('button', { name: 'ログアウト' }).click()
  await invited.getByLabel('メールアドレス').fill(email)
  await invited.getByLabel('パスワード').fill('second password')
  await invited.getByRole('button', { name: 'ログイン' }).click()
  await expect(
    invited.getByRole('heading', { name: `こんにちは、改名 ${stamp} さん` }),
  ).toBeVisible()

  await invited.getByRole('button', { name: 'ログアウト' }).click()
  await invited.getByRole('link', { name: 'パスワードを忘れたとき' }).click()
  await invited.getByLabel('メールアドレス').fill(email)
  await invited.getByRole('button', { name: 'リンクを送る' }).click()
  await expect(invited.getByRole('status')).toContainText(`${email} が登録されていれば`)
  await context.close()
})
