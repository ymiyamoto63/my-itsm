import { expect, signOut, test } from './fixtures'
import type { Page } from '@playwright/test'

const tokyoMonth = new Intl.DateTimeFormat('en-CA', {
  timeZone: 'Asia/Tokyo',
  year: 'numeric',
  month: '2-digit',
})
  .format(new Date())
  .slice(0, 7)

async function openReport(page: Page) {
  await page.getByLabel('顧客企業').selectOption({ label: 'サンプル商事' })
  await page.getByLabel('月').fill(tokyoMonth)
  const created = page.getByRole('group', { name: '受付' }).locator('p').nth(1)
  await expect(created).toHaveText(/^\d+$/)
  return created
}

test('staff count the requests of a customer company by contract for the month', async ({
  page,
  signIn,
}) => {
  await signIn('admin', 'customer-reports')
  const before = Number(await (await openReport(page)).textContent())
  await signOut(page)

  await signIn('customer', 'portal/NET')
  await page.getByRole('link', { name: /通信の障害/ }).click()
  await page.getByLabel('件名').fill(`月次の報告に載る障害 ${String(Date.now())}`)
  await page.getByLabel('影響の大きさ').selectOption('全社')
  await page.getByLabel('止まっている業務').fill('拠点からの通信')
  await page.getByRole('button', { name: '送信' }).click()
  await expect(page).toHaveURL(/\/requests\/NET-\d+$/)
  await page.goto('my-report')
  await page.getByLabel('月').fill(tokyoMonth)
  await expect(
    page
      .getByRole('table', { name: '契約ごと' })
      .getByRole('row')
      .filter({ hasText: 'ネットワーク' })
      .first(),
  ).toBeVisible()
  await signOut(page)

  await signIn('admin', 'customer-reports')
  await expect(await openReport(page)).toHaveText(String(before + 1))
  const contracts = page.getByRole('table', { name: '契約ごと' })
  await expect(contracts.getByRole('row').filter({ hasText: 'ネットワーク' }).first()).toBeVisible()
  await expect(
    contracts.getByRole('row').filter({ hasText: 'ネットワーク' }).first(),
  ).toContainText(/目標 99\.9% (を達成|に未達)/)
  await expect(page.getByRole('group', { name: '稼働率の目標の達成' })).toContainText(
    /\d+ \/ \d+ 契約/,
  )
  await expect(page.getByRole('button', { name: '印刷する' })).toBeVisible()
})
