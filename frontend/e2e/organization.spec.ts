import { expect, test } from './fixtures'

test('a customer shares a request with their organization', async ({ page, signIn, browser }) => {
  const organization = `総務部 ${String(Date.now())}`
  const summary = `会議室のプロジェクターが映らない ${String(Date.now())}`

  await signIn('admin', '/admin/organizations')
  await page.getByRole('textbox', { name: '組織名' }).fill(organization)
  await page.getByRole('button', { name: '組織を追加' }).click()
  await expect(page.getByRole('button', { name: organization })).toHaveAttribute(
    'aria-current',
    'true',
  )
  const email = page.getByRole('textbox', { name: 'お客様のメールアドレス' })
  await email.fill('customer@example.com')
  await page.getByRole('button', { name: 'メンバーを追加' }).click()
  await expect(page.getByText('顧客 一郎')).toBeVisible()
  await email.fill('customer2@example.com')
  await page.getByRole('button', { name: 'メンバーを追加' }).click()
  await expect(page.getByText('顧客 二郎')).toBeVisible()
  await page.getByRole('button', { name: 'ログアウト' }).click()

  await signIn('customer', '/portal/IT')
  await page.getByRole('link', { name: /PC・ソフトウェアのトラブル/ }).click()
  await page.getByLabel('要約').fill(summary)
  await page.getByLabel('影響の大きさ').selectOption('チーム全体')
  await page.getByLabel('共有先').selectOption({ label: organization })
  await page.getByRole('button', { name: '送信' }).click()
  await expect(page.getByText(`${organization} に共有`)).toBeVisible()

  const colleagueContext = await browser.newContext()
  const colleague = await colleagueContext.newPage()
  await colleague.goto('/requests')
  await colleague.getByLabel('メールアドレス').fill('customer2@example.com')
  await colleague.getByLabel('パスワード').fill('password')
  await colleague.getByRole('button', { name: 'ログイン' }).click()
  await colleague.getByRole('radio', { name: '組織に共有された依頼' }).click()
  await colleague.getByRole('link', { name: new RegExp(summary) }).click()
  await colleague.getByRole('textbox', { name: '返信' }).fill('別の会議室でも映りません')
  await colleague.getByRole('button', { name: '返信する' }).click()
  await expect(colleague.getByText('別の会議室でも映りません')).toBeVisible()
  await expect(colleague.getByRole('button', { name: '解決済みにする' })).toHaveCount(0)
  await colleagueContext.close()

  await expect(page.getByText('別の会議室でも映りません')).toBeVisible()
})
