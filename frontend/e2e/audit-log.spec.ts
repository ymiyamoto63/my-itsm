import { expect, statusMessage, test } from './fixtures'

test('an admin sees who invited a user and with which role', async ({ page, signIn }) => {
  const stamp = String(Date.now())
  const name = `監査 ${stamp}`
  await signIn('admin', 'admin/users')
  await page.getByLabel('メールアドレス', { exact: true }).fill(`audited.${stamp}@example.com`)
  await page.getByLabel('表示名', { exact: true }).fill(name)
  await page.getByLabel('ロール', { exact: true }).selectOption({ label: 'エージェント' })
  await page.getByRole('button', { name: '招待する' }).click()
  await expect(statusMessage(page)).toContainText(`${name} さんに招待のメールを送りました`)

  await page.getByRole('link', { name: '監査ログ' }).click()
  await expect(page.getByRole('heading', { name: '監査ログ' })).toBeVisible()
  const entry = page.getByRole('listitem').filter({ hasText: name })
  await expect(entry).toContainText('ユーザーを招待')
  await expect(entry).toContainText(/ロール:\s*エージェント/)

  const areas = page.getByRole('group', { name: '表示する設定' })
  await areas.getByRole('button', { name: 'サービス' }).click()
  await expect(areas.getByRole('button', { name: 'サービス' })).toHaveAttribute(
    'aria-pressed',
    'true',
  )
  await expect(entry).toHaveCount(0)
  await areas.getByRole('button', { name: '資産' }).click()
  await expect(entry).toHaveCount(0)
  await areas.getByRole('button', { name: 'ユーザー' }).click()
  await expect(entry.first()).toContainText('ユーザーを招待')
})
