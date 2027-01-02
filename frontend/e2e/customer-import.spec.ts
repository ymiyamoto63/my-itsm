import { expect, statusMessage, test } from './fixtures'

test('an admin imports customer companies, organizations and customers from a CSV file', async ({
  page,
  signIn,
}) => {
  const stamp = String(Date.now())
  const company = `取り込み商事 ${stamp}`
  const organization = `取り込み商事 大阪支店 ${stamp}`
  const header = '顧客企業,組織,メールアドレス,名前'
  const csv = (rows: string[]) => ({
    name: 'customers.csv',
    mimeType: 'text/csv',
    buffer: Buffer.from(String.fromCodePoint(0xfeff) + [header, ...rows].join('\r\n') + '\r\n'),
  })
  const rows = [
    `${company},${organization},import-${stamp}@example.com,取り込み 花子`,
    `${company},${organization},customer@example.com,`,
  ]

  await signIn('admin', 'admin/organizations')
  await page.getByRole('button', { name: 'CSV から取り込む' }).click()
  const panel = page.getByRole('region', { name: 'CSV から顧客企業・組織・お客様を取り込む' })
  await panel
    .getByLabel('CSV のファイル')
    .setInputFiles(csv([...rows, `${company},${organization},network.lead@example.com,`]))
  const problems = panel.getByRole('table', { name: '取り込めない行' })
  await expect(problems.getByRole('row')).toHaveCount(2)
  await expect(problems.getByRole('row').nth(1)).toContainText('4')
  await expect(problems.getByRole('row').nth(1)).toContainText('スタッフのアカウントです。')
  await expect(panel.getByRole('button', { name: '取り込む' })).toBeDisabled()

  await panel.getByLabel('CSV のファイル').setInputFiles(csv(rows))
  await expect(panel.getByText('customers.csv の 2 行は、すべて取り込めます。')).toContainText(
    '新しい顧客企業 1、新しい組織 1、招待するお客様 1、組織に加えるメンバー 2。',
  )
  await panel.getByRole('button', { name: '取り込む' }).click()
  await expect(statusMessage(panel)).toContainText('取り込みました。')

  await page.getByRole('button', { name: organization, exact: true }).click()
  await expect(page.getByText('取り込み 花子')).toBeVisible()
  await expect(page.getByText('顧客 一郎')).toBeVisible()
})
