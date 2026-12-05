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
