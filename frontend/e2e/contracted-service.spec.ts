import { expect, signOut, test } from './fixtures'

test('a request type takes in a service and agents see the reporter contract', async ({
  page,
  signIn,
}) => {
  const summary = `ポータルのアカウント ${String(Date.now())}`
  await signIn('admin', 'admin/projects/IT')
  await page.getByRole('button', { name: /アカウントの申請/ }).click()
  const typeService = page.getByRole('region', { name: '受け付けるサービス' })
  await expect(typeService.getByRole('combobox').locator('option:checked')).toHaveText(
    '社内ポータル',
  )
  await signOut(page)

  await signIn('customer', 'portal/IT')
  await page.getByRole('link', { name: /アカウントの申請/ }).click()
  await page.getByLabel('要約').fill(summary)
  await page.getByLabel('対象のシステム').selectOption('メール')
  await page.getByLabel('申請の理由').fill('異動のため')
  await page.getByRole('button', { name: '送信' }).click()
  await expect(page).toHaveURL(/\/requests\/IT-\d+$/)
  const key = page.url().split('/').at(-1) ?? ''
  await signOut(page)

  await signIn('agent', `queue/${key}`)
  const intake = page.getByRole('region', { name: '受け付けたサービス' })
  await expect(intake).toContainText('社内ポータル')
  const contract = intake.getByRole('list', { name: '報告者の契約' }).getByRole('listitem')
  await expect(contract).toContainText('サンプル商事 (企業全体)')
  await expect(contract).toContainText('2026-04-01 〜 期限なし')
  await expect(contract).toContainText('プラン: 標準')
  await expect(contract).toContainText('適用中')
  await expect(intake).toContainText('SLA のプラン: 標準')
})

test('a request type needs an option of its service', async ({ page, signIn }) => {
  await signIn('admin', 'admin/projects/IT')
  await page.getByRole('button', { name: /メールの復元/ }).click()
  const typeService = page.getByRole('region', { name: '受け付けるサービス' })
  await expect(
    typeService.getByRole('combobox', { name: '受け付けるサービス' }).locator('option:checked'),
  ).toHaveText('メール')
  await expect(
    typeService.getByRole('combobox', { name: '必要なオプション' }).locator('option:checked'),
  ).toHaveText('アーカイブ復元 が必要')
})

test('the plan of the reporter contract sets the SLA of a new request', async ({
  page,
  signIn,
}) => {
  await signIn('admin', 'admin/projects/IT?section=sla')
  await page.getByLabel('目標を決める対象').selectOption({ label: 'メール の プレミアム' })
  await expect(page.getByRole('radio', { name: '24 時間 365 日' })).toBeChecked()
  const goal = page.getByLabel('中 の解決までの目標 (時間)')
  await expect(goal).toHaveAttribute('placeholder', '16')
  await goal.fill('6')
  await page.getByRole('button', { name: '保存' }).click()
  await expect(page.getByRole('status')).toHaveText('保存しました')
  await signOut(page)

  await signIn('customer', 'portal/IT')
  await page.getByRole('link', { name: /メールの復元/ }).click()
  await page.getByLabel('要約').fill(`消えたメール ${String(Date.now())}`)
  await page.getByRole('button', { name: '送信' }).click()
  await expect(page).toHaveURL(/\/requests\/IT-\d+$/)
  const key = page.url().split('/').at(-1) ?? ''
  await signOut(page)

  await signIn('agent', `queue/${key}`)
  const intake = page.getByRole('region', { name: '受け付けたサービス' })
  await expect(intake).toContainText('SLA のプラン: プレミアム')
  await expect(intake.getByRole('listitem').filter({ hasText: '適用中' })).toContainText(
    'プラン: プレミアム',
  )
})
