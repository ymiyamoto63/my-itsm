import { expect, signOut, statusMessage, test } from './fixtures'

test('requests of a service follow the workflow its admin draws', async ({ page, signIn }) => {
  const key = `WF${String(Date.now() % 1_000_000)}`
  await signIn('admin', 'services')
  await page.getByRole('button', { name: 'サービスを追加' }).click()
  await page.getByLabel('名前').fill('承認つきのサービス')
  await page.getByLabel('キー').fill(key)
  await page.getByLabel('主管部').selectOption('システム管理部')
  await page.getByRole('button', { name: '作成' }).click()
  await page.getByRole('button', { name: /リクエストタイプを追加/ }).click()
  await page.getByLabel('リクエストタイプ名').fill('備品の購入')
  await page.getByRole('button', { name: '保存' }).click()
  await expect(page.getByRole('button', { name: /備品の購入/ })).toBeVisible()

  await expect(page.getByRole('group', { name: 'SLA と通知' }).getByRole('link')).toHaveText([
    'SLA',
    'お客様への通知',
  ])
  await page
    .getByRole('group', { name: '受付' })
    .getByRole('link', { name: 'ワークフロー' })
    .click()
  await page.getByLabel('1 番目のステータス名').fill('受付')
  await page.getByRole('button', { name: 'ステータスを追加' }).click()
  await page.getByLabel('6 番目のステータス名').fill('承認待ち')
  const deadEnd = page.getByText('解決済みに行き着きません: 承認待ち')
  await expect(deadEnd).toBeVisible()
  await expect(page.getByRole('button', { name: '保存' })).toBeDisabled()
  for (const target of ['対応中', 'お客様の返信待ち', '解決済み', '承認待ち']) {
    await page.getByRole('button', { name: `「受付」から「${target}」に移れる` }).click()
  }
  await page.getByRole('button', { name: '「承認待ち」から「対応中」に移れる' }).click()
  await expect(deadEnd).toBeHidden()
  await page.getByRole('button', { name: '保存' }).click()
  await expect(statusMessage(page)).toHaveText('保存しました')
  await page.reload()
  await expect(page.getByLabel('6 番目のステータス名')).toHaveValue('承認待ち')
  await expect(
    page.getByRole('button', { name: '「受付」から「承認待ち」に移れる' }),
  ).toHaveAttribute('aria-pressed', 'true')
  await signOut(page)

  await signIn('customer', `portal/${key}`)
  await page.getByRole('link', { name: /備品の購入/ }).click()
  await page.getByLabel('件名').fill('モニターを 1 台買いたい')
  await page.getByRole('button', { name: '送信' }).click()
  await expect(page.getByText('受付', { exact: true })).toBeVisible()
  const requestKey = page.url().split('/').at(-1) ?? ''
  await signOut(page)

  await signIn('system.regular', `queue/${requestKey}`)
  await expect(page.getByRole('button', { name: '対応中' })).toHaveCount(0)
  await page.getByRole('button', { name: '承認待ち' }).click()
  await expect(page.getByText('ステータスを「受付」から「承認待ち」に変更しました')).toBeVisible()
  await expect(page.getByRole('button', { name: '対応中' })).toBeVisible()
})
