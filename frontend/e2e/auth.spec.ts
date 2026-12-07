import { expect, signOut, test } from './fixtures'

test('after signing out, the next person signs in as themselves', async ({ page, signIn }) => {
  await signIn('admin')
  await expect(page.getByRole('heading', { name: '自分の仕事', level: 1 })).toBeVisible()

  await signOut(page)
  await expect(page.getByRole('button', { name: 'ログイン' })).toBeVisible()

  await page.getByLabel('メールアドレス').fill('customer@example.com')
  await page.getByLabel('パスワード').fill('password')
  await page.getByRole('button', { name: 'ログイン' }).click()

  await expect(page.getByRole('button', { name: 'ユーザーメニュー' })).toBeVisible()
  await expect(page.getByRole('heading', { name: 'こんにちは、顧客 一郎 さん' })).toBeVisible()
  await expect(page.getByText('管理者 太郎')).toHaveCount(0)
})
