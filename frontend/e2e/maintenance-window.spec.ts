import { expect, openSection, signOut, test } from './fixtures'

const dayNames = ['SUNDAY', 'MONDAY', 'TUESDAY', 'WEDNESDAY', 'THURSDAY', 'FRIDAY', 'SATURDAY']

test('a change planned outside the maintenance window of an affected customer is marked', async ({
  page,
  signIn,
}) => {
  const at = new Date()
  at.setDate(at.getDate() + 7)
  const day = `${String(at.getFullYear())}-${String(at.getMonth() + 1).padStart(2, '0')}-${String(at.getDate()).padStart(2, '0')}`

  await signIn('admin', 'admin/organizations')
  await page.getByRole('button', { name: '顧客企業 サンプル商事', exact: true }).click()
  const windows = page.getByRole('region', { name: 'メンテナンスの時間帯' })
  await windows.getByRole('button', { name: '時間帯を足す' }).click()
  const row = windows.getByRole('group', { name: 'メンテナンスの時間帯 1' })
  await row.getByLabel('曜日').selectOption(dayNames[at.getDay()] ?? 'MONDAY')
  await row.getByLabel('開始').fill('01:00')
  await row.getByLabel('終了').fill('05:00')
  await windows.getByRole('button', { name: '保存' }).click()
  await expect(page.getByText('メンテナンスの時間帯を保存しました')).toBeVisible()
  await signOut(page)

  await signIn('network.lead', 'portal/NET')
  await page.getByRole('link', { name: /構成の変更/ }).click()
  await page.getByLabel('件名').fill(`時間帯の外の切り替え ${String(Date.now())}`)
  await page.getByRole('button', { name: '送信' }).click()
  await expect(page).toHaveURL(/\/requests\/NET-\d+$/)
  const key = page.url().split('/').at(-1) ?? ''
  await page.goto(`queue/${key}`)
  await openSection(page, '影響するサービス')
  await page
    .getByRole('region', { name: '影響するサービス' })
    .getByLabel('サービスを付ける')
    .selectOption({ label: 'ネットワーク' })
  const card = page.getByRole('region', { name: '変更', exact: true })
  await card.getByLabel('開始').fill(`${day}T10:00`)
  await card.getByLabel('終了').fill(`${day}T11:00`)
  await card.getByRole('button', { name: '保存', exact: true }).click()
  const customers = card.getByRole('group', { name: '顧客のメンテナンスの時間帯' })
  await expect(customers.getByRole('listitem').filter({ hasText: 'サンプル商事' })).toContainText(
    '時間帯の外です',
  )
  await signOut(page)

  await signIn('admin', 'admin/organizations')
  await page.getByRole('button', { name: '顧客企業 サンプル商事', exact: true }).click()
  await windows.getByRole('button', { name: '外す' }).click()
  await windows.getByRole('button', { name: '保存' }).click()
  await expect(windows.getByText('時間帯はありません (いつでも作業できます)。')).toBeVisible()
})
