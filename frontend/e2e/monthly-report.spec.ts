import { confirmIn, expect, test } from './fixtures'

test('an admin sends the monthly report of a customer company to chosen customers', async ({
  page,
  signIn,
}) => {
  await signIn('admin', 'admin/organizations')
  await page.getByRole('button', { name: '顧客企業 サンプル商事', exact: true }).click()
  const report = page.getByRole('region', { name: '月次の報告' })
  await report.getByLabel('送る日').selectOption('15')
  await report.getByRole('checkbox', { name: '顧客 一郎' }).check()
  await report.getByRole('button', { name: '保存' }).click()
  await expect(report.getByText('毎月 15 日に 顧客 一郎 さんへ送ります。')).toBeVisible()

  await report.getByRole('button', { name: '送るのをやめる' }).click()
  await confirmIn(page, '送るのをやめる')
  await expect(report.getByText('送っていません。')).toBeVisible()
})

test('a monthly report link opens the report of that month', async ({ page, signIn }) => {
  await signIn('customer', 'my-report?month=2026-01')
  await expect(page.getByLabel('月')).toHaveValue('2026-01')
})
