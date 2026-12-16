import { expect, statusMessage, test } from './fixtures'

test('a customer answers only the questions their earlier choice calls for', async ({
  page,
  signIn,
}) => {
  await signIn('customer', 'portal/NET')
  await expect(page.getByText('平日 9 時から 18 時まで受け付けています。')).toBeVisible()
  await page.getByRole('link', { name: /通信の障害/ }).click()

  await expect(page.getByLabel('止まっている業務')).toHaveCount(0)
  await page.getByLabel('影響の大きさ').selectOption('全社')
  await expect(page.getByLabel('止まっている業務')).toBeVisible()
  await page.getByLabel('件名').fill(`全社でメールが届かない ${String(Date.now())}`)
  await page.getByRole('button', { name: '送信' }).click()
  await expect(page.getByText('入力してください').first()).toBeVisible()
  await page.getByLabel('影響の大きさ').selectOption('自分だけ')
  await expect(page.getByLabel('止まっている業務')).toHaveCount(0)
  await page.getByLabel('影響の大きさ').selectOption('全社')
  await page.getByLabel('止まっている業務').fill('受注の連絡')
  await page.getByRole('button', { name: '送信' }).click()
  await expect(page).toHaveURL(/\/requests\/NET-\d+$/)
  await expect(page.getByText('受注の連絡')).toBeVisible()
  await expect(page.locator('[data-test="service-mark"]')).toHaveAttribute('data-icon', 'NETWORK')
})

test('an admin sets the portal look and a field shown for one option', async ({ page, signIn }) => {
  const key = `PL${String(Date.now() % 1_000_000)}`
  await signIn('admin', 'services')
  await page.getByRole('button', { name: 'サービスを追加' }).click()
  await page.getByLabel('名前').fill('見た目の確認')
  await page.getByLabel('キー').fill(key)
  await page.getByLabel('主管部').selectOption('ネットワーク部')
  await page.getByRole('button', { name: '作成' }).click()

  await page.getByRole('link', { name: 'ポータル' }).click()
  await page.getByLabel('案内文').fill('急ぎは内線 5678 へ')
  await page.getByText('緑', { exact: true }).click()
  const banner = page.locator('[data-test="portal-banner"]')
  await expect(banner).toHaveAttribute('data-color', 'GREEN')
  await page.getByText('クラウド', { exact: true }).click()
  await expect(banner.locator('[data-test="service-mark"]')).toHaveAttribute('data-icon', 'CLOUD')
  await expect(banner).toContainText('急ぎは内線 5678 へ')
  const look = page.locator('form').filter({ has: page.getByLabel('案内文') })
  await look.getByRole('button', { name: '保存' }).click()
  await expect(statusMessage(look)).toHaveText('ポータルの見た目を保存しました')

  await page.getByRole('link', { name: 'リクエストタイプ' }).click()
  await page.getByRole('button', { name: /リクエストタイプを追加/ }).click()
  await page.getByLabel('リクエストタイプ名').fill('PC の設定の変更')
  await page.getByLabel('作業の種類').selectOption('変更')
  await page.getByRole('button', { name: '項目を追加' }).click()
  const rows = page.locator('[data-test="field-row"]')
  await rows.nth(0).locator('[data-test="field-label"]').fill('OS')
  await rows.nth(0).locator('[data-test="field-kind"]').selectOption('SELECT')
  await rows.nth(0).locator('[data-test="field-options"]').fill('Windows\nMac')
  await page.getByRole('button', { name: '項目を追加' }).click()
  await rows.nth(1).locator('[data-test="field-label"]').fill('macOS のバージョン')
  await rows.nth(1).getByLabel('表示する条件').selectOption({ label: '「OS」が「Mac」のとき' })
  await page.getByRole('button', { name: '保存' }).click()
  await expect(page.getByRole('button', { name: /PC の設定の変更/ })).toBeVisible()

  await page.goto(`portal/${key}`)
  await expect(page.locator('[data-test="portal-banner"]')).toHaveAttribute('data-color', 'GREEN')
  await expect(
    page.locator('[data-test="portal-banner"] [data-test="service-mark"]'),
  ).toHaveAttribute('data-icon', 'CLOUD')
  await page.getByRole('link', { name: /PC の設定の変更/ }).click()
  await expect(page.getByLabel('macOS のバージョン')).toHaveCount(0)
  await page.getByLabel('OS').selectOption('Mac')
  await expect(page.getByLabel('macOS のバージョン')).toBeVisible()
})
