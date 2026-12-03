import { expect, signOut, test } from './fixtures'

test('an agent reads the report of the requests of a project', async ({ page, signIn }) => {
  await signIn('customer', 'portal/IT')
  await page.getByRole('link', { name: /PC・ソフトウェアのトラブル/ }).click()
  await page.getByLabel('要約').fill(`集計の確認 ${String(Date.now())}`)
  await page.getByLabel('影響の大きさ').selectOption('自分だけ')
  await page.getByRole('button', { name: '送信' }).click()
  await expect(page).toHaveURL(/\/requests\/IT-\d+$/)
  await signOut(page)

  await signIn('agent', '')
  await page.getByRole('link', { name: 'レポート' }).click()
  await page.getByLabel('プロジェクト').selectOption({ label: 'IT ヘルプデスク (IT)' })
  await page.getByRole('button', { name: '直近 7 日' }).click()

  await expect(page.getByRole('group', { name: '作成' })).toContainText(/[1-9]\d*/)
  await expect(
    page
      .getByRole('region', { name: '独自の SLA の指標' })
      .getByRole('listitem', { name: /^着手まで: 達成率/ }),
  ).toBeVisible()
  await expect(
    page.getByRole('region', { name: '日ごとの件数' }).getByRole('listitem'),
  ).toHaveCount(7)
  await expect(
    page
      .getByRole('region', { name: 'リクエストタイプごと' })
      .getByText('PC・ソフトウェアのトラブル'),
  ).toBeVisible()
  await expect(
    page.getByRole('region', { name: '担当者ごと' }).getByText('未割り当て'),
  ).toBeVisible()

  await page.getByLabel('開始日').fill('2026-01-01')
  await page.getByLabel('終了日').fill('2026-06-30')
  await expect(page.getByRole('alert')).toContainText('92 日以内')
})
