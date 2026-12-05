import { expect, test } from './fixtures'

test('an admin sets a rule to tell a Teams channel about new requests', async ({
  page,
  signIn,
}) => {
  const name = `Teams に知らせる ${String(Date.now())}`
  await signIn('admin', 'admin/support-desks/NET?section=automation')
  await page.getByRole('button', { name: '新しいルール' }).click()
  await page.getByLabel('ルール名').fill(name)
  await page.getByLabel('1 番目の操作').selectOption('CHAT')
  await expect(page.getByText('Slack の「Incoming Webhooks」')).toBeVisible()
  await page.getByLabel('送り先のサービス').selectOption({ label: 'Teams' })
  await expect(page.getByText('Teams の「ワークフロー」')).toBeVisible()
  const save = page.getByRole('button', { name: '保存' })
  await page
    .getByLabel('チャンネルの Webhook の URL')
    .fill('https://teams.example.com/workflows/desk')
  await expect(save).toBeDisabled()
  await page.getByLabel('チャットに送る文').fill('新しい依頼が届きました')
  await page.getByLabel('有効').uncheck()
  await save.click()

  const rule = page.getByRole('article', { name })
  await expect(rule).toContainText('Teams に「新しい依頼が届きました」')
  await rule.getByRole('button', { name: '編集' }).click()
  await expect(page.getByLabel('チャンネルの Webhook の URL')).toHaveValue(
    'https://teams.example.com/workflows/desk',
  )
  await page.getByRole('button', { name: 'キャンセル' }).click()

  await rule.getByRole('button', { name: '削除' }).click()
  await rule.getByRole('button', { name: '削除' }).last().click()
  await expect(rule).toHaveCount(0)
})
