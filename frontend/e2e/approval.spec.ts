import { expect, test } from './fixtures'

test('an approver lets a request through from their approvals', async ({ page, signIn }) => {
  const key = `AP${String(Date.now() % 1_000_000)}`
  const summary = `ノート PC を買いたい ${String(Date.now())}`
  await signIn('admin', '/admin/projects')
  await page.getByRole('button', { name: '新しいプロジェクト' }).click()
  await page.getByLabel('名前').fill('購買')
  await page.getByLabel('キー').fill(key)
  await page.getByRole('button', { name: '作成' }).click()
  await page.getByRole('button', { name: /新しいリクエストタイプ/ }).click()
  await page.getByLabel('リクエストタイプ名').fill('購入の申請')
  await page.getByRole('button', { name: '保存' }).click()
  await expect(page.getByRole('button', { name: /購入の申請/ })).toBeVisible()

  await page.getByRole('link', { name: 'ワークフロー' }).click()
  await page.getByRole('checkbox', { name: '「サポート待ち」で承認を求める' }).check()
  await page.getByLabel('承認者のメールアドレス').fill('agent@example.com')
  await page.getByLabel('承認されたら').selectOption({ label: '対応中' })
  await page.getByLabel('却下されたら').selectOption({ label: '解決済み' })
  await page.getByRole('button', { name: '保存' }).click()
  await expect(page.getByRole('status')).toHaveText('保存しました')
  await page.getByRole('button', { name: 'ログアウト' }).click()

  await signIn('customer', `/portal/${key}`)
  await page.getByRole('link', { name: /購入の申請/ }).click()
  await page.getByLabel('要約').fill(summary)
  await page.getByRole('button', { name: '送信' }).click()
  const approval = page.getByRole('region', { name: '承認待ち' })
  await expect(approval).toBeVisible()
  await expect(approval.getByRole('button', { name: '承認する' })).toHaveCount(0)
  await page.getByRole('button', { name: 'ログアウト' }).click()

  await signIn('agent')
  await page.getByRole('link', { name: '承認', exact: true }).click()
  await page.getByRole('link', { name: new RegExp(summary) }).click()
  await page.getByRole('button', { name: '承認する' }).click()
  await expect(page.getByText(/さんが承認しました/)).toBeVisible()
  await expect(page.getByRole('region', { name: '承認待ち' })).toHaveCount(0)
  await expect(page.getByText('対応中', { exact: true }).first()).toBeVisible()
})
