import { expect, statusMessage, test } from './fixtures'

test('customers create their own account while an admin allows it', async ({
  page,
  browser,
  signIn,
}) => {
  const stamp = String(Date.now())
  const email = `self.${stamp}@example.com`
  await signIn('admin', 'admin/users')
  const allow = page.getByLabel('お客様が自分でアカウントを作れるようにする')
  await allow.check()
  await expect(allow).toBeChecked()
  await expect(allow).toBeEnabled()

  const context = await browser.newContext()
  const visitor = await context.newPage()
  await visitor.goto('login')
  await visitor.getByRole('link', { name: 'アカウントを作る' }).click()
  await visitor.getByLabel('メールアドレス').fill(email)
  await visitor.getByLabel('名前').fill(`自分 ${stamp}`)
  await visitor.getByRole('button', { name: '確認のメールを送る' }).click()
  await expect(statusMessage(visitor)).toContainText(`${email} にメールを送りました`)

  await page.getByRole('searchbox', { name: '名前かメールアドレスで探す' }).fill(email)
  await expect(page.getByRole('row', { name: new RegExp(stamp) })).toContainText('招待中')
  await expect(page.getByRole('row', { name: new RegExp(stamp) })).toContainText('お客様')

  await allow.uncheck()
  await expect(allow).not.toBeChecked()
  await expect(allow).toBeEnabled()
  await visitor.goto('login')
  await expect(visitor.getByRole('link', { name: 'パスワードを忘れたとき' })).toBeVisible()
  await expect(visitor.getByRole('link', { name: 'アカウントを作る' })).toHaveCount(0)
  await context.close()
})
