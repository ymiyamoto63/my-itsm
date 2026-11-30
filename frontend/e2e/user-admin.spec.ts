import { expect, test } from './fixtures'

test('an invited agent sets a password, signs in, and is locked out once deactivated', async ({
  page,
  browser,
  signIn,
}) => {
  const stamp = String(Date.now())
  const email = `invited.${stamp}@example.com`
  const name = `新人 ${stamp}`
  await signIn('admin', '/admin/users')
  await expect(page.getByRole('heading', { name: 'ユーザー', exact: true })).toBeVisible()

  await page.getByLabel('メールアドレス', { exact: true }).fill(email)
  await page.getByLabel('表示名', { exact: true }).fill(name)
  await page.getByLabel('ロール', { exact: true }).selectOption({ label: 'エージェント' })
  await page.getByRole('button', { name: '招待する' }).click()
  await expect(page.getByRole('status')).toContainText(`${name} さんに招待のメールを送りました`)
  const link = await page.getByLabel('招待のリンク').inputValue()

  const invitedContext = await browser.newContext()
  const invited = await invitedContext.newPage()
  await invited.goto(new URL(link).pathname)
  await expect(
    invited.getByText(`${name} さん、サインインに使うパスワードを決めてください`),
  ).toBeVisible()
  await invited.getByLabel('新しいパスワード').fill('correct horse battery')
  await invited.getByLabel('もう一度入力').fill('correct horse batter')
  await invited.getByRole('button', { name: 'パスワードを決めてサインイン' }).click()
  await expect(invited.getByRole('alert')).toHaveText('2 つのパスワードが一致しません。')
  await invited.getByLabel('もう一度入力').fill('correct horse battery')
  await invited.getByRole('button', { name: 'パスワードを決めてサインイン' }).click()
  await expect(invited.getByRole('button', { name: 'ユーザーメニュー' })).toBeVisible()
  await expect(invited.getByRole('heading', { name: `こんにちは、${name} さん` })).toBeVisible()

  await page.getByRole('searchbox', { name: '名前かメールアドレスで探す' }).fill(email)
  await page.getByRole('button', { name }).click()
  const editor = page.getByRole('region', { name })
  await expect(page.getByRole('row', { name: new RegExp(stamp) })).toContainText('有効')
  await editor.getByLabel('サインインを許可する').uncheck()
  await editor.getByRole('button', { name: '保存' }).click()
  await expect(editor.getByRole('status')).toHaveText('保存しました。')
  await expect(page.getByRole('row', { name: new RegExp(stamp) })).toContainText('無効')

  await invited.reload()
  await expect(invited.getByRole('heading', { name: 'ログイン' })).toBeVisible()
  await invitedContext.close()
})
