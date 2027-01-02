import { expect, signOut, statusMessage, test } from './fixtures'

test('an admin defines an SLA metric of its own and the agent sees its clock', async ({
  page,
  signIn,
}) => {
  const key = `SLM${String(Date.now() % 1_000_000)}`
  await signIn('admin', 'services')
  await page.getByRole('button', { name: 'サービスを追加' }).click()
  await page.getByLabel('名前').fill('指標を足すサービス')
  await page.getByLabel('キー').fill(key)
  await page.getByLabel('主管部').selectOption('システム管理部')
  await page.getByRole('button', { name: '作成' }).click()
  await page.getByRole('button', { name: /リクエストタイプを追加/ }).click()
  await page.getByLabel('リクエストタイプ名').fill('調査の依頼')
  await page.getByRole('button', { name: '保存' }).click()
  await expect(page.getByRole('button', { name: /調査の依頼/ })).toBeVisible()
  await page.getByRole('link', { name: 'SLA' }).click()

  const editor = page.locator('form').filter({ hasText: '測り始め' })
  const names = editor.getByLabel('指標の名前')
  await expect(names).toHaveCount(2)
  await expect(names.nth(0)).toHaveValue('初回応答')
  await expect(names.nth(1)).toHaveValue('解決')
  await editor.getByRole('button', { name: '指標を追加' }).click()
  const added = editor.locator('[data-test="sla-metric"]').nth(2)
  await added.getByLabel('指標の名前').fill('着手まで')
  await added.getByLabel('測り始め').selectOption({ label: '依頼が届いたとき' })
  await added.getByLabel('測り終わり').selectOption({ label: '対応を始めたとき' })
  await editor.getByLabel('中 の着手までの目標 (時間)').fill('4')
  await editor.getByRole('button', { name: '保存' }).click()
  await expect(statusMessage(editor)).toHaveText('保存しました')

  await page.reload()
  await expect(names.nth(2)).toHaveValue('着手まで')
  await expect(editor.getByLabel('中 の着手までの目標 (時間)')).toHaveValue('4')
  await signOut(page)

  await signIn('customer', `portal/${key}`)
  await page.getByRole('link', { name: /調査の依頼/ }).click()
  await page.getByLabel('件名').fill('ログを調べてほしい')
  await page.getByRole('button', { name: '送信' }).click()
  await expect(page.getByText('ログを調べてほしい')).toBeVisible()
  const requestKey = page.url().split('/').at(-1) ?? ''
  await signOut(page)

  await signIn('system.regular', `queue/${requestKey}`)
  const clock = page.getByRole('listitem').filter({ hasText: '着手まで' })
  await expect(clock).toContainText('目標 4時間')
  await expect(clock).toContainText('残り')
})
