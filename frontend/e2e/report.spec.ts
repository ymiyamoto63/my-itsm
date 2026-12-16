import { expect, signOut, test } from './fixtures'

test('an agent reads the report of the requests of a service', async ({ page, signIn }) => {
  await signIn('customer', 'portal/NET')
  await page.getByRole('link', { name: /通信の障害/ }).click()
  await page.getByLabel('件名').fill(`集計の確認 ${String(Date.now())}`)
  await page.getByLabel('影響の大きさ').selectOption('自分だけ')
  await page.getByRole('button', { name: '送信' }).click()
  await expect(page).toHaveURL(/\/requests\/NET-\d+$/)
  await signOut(page)

  await signIn('network.lead', '')
  await page.getByRole('link', { name: '依頼の統計', exact: true }).click()
  await page
    .getByRole('combobox', { name: /^サービス/ })
    .selectOption({ label: 'ネットワーク (NET)' })
  await page.getByRole('button', { name: '直近 7 日' }).click()

  await expect(page.getByRole('group', { name: '作成' })).toContainText(/[1-9]\d*/)
  await expect(
    page
      .getByRole('region', { name: 'SLA の達成率' })
      .getByRole('listitem', { name: /^着手まで: 達成率/ }),
  ).toBeVisible()
  await expect(
    page.getByRole('region', { name: '日ごとの件数' }).getByRole('listitem'),
  ).toHaveCount(7)
  await expect(
    page.getByRole('region', { name: 'リクエストタイプごと' }).getByText('通信の障害'),
  ).toBeVisible()
  await expect(
    page.getByRole('region', { name: '担当者ごと' }).getByText('未割り当て'),
  ).toBeVisible()

  await page.getByLabel('開始日').fill('2026-01-01')
  await page.getByLabel('終了日').fill('2026-06-30')
  await expect(page.getByRole('alert')).toContainText('92 日以内')
})
