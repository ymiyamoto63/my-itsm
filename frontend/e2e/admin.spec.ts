import { expect, statusMessage, test } from './fixtures'

test('an admin edits a request type and previews the portal form', async ({ page, signIn }) => {
  await signIn('admin')

  await page.getByRole('link', { name: 'サービス', exact: true }).click()
  await page.getByRole('link', { name: 'ネットワーク', exact: true }).click()
  await page.getByRole('link', { name: 'リクエストタイプ' }).click()
  await page.getByRole('button', { name: /アカウントの申請/ }).click()

  const preview = page.locator('[inert]')
  await expect(preview.getByText('件名')).toBeVisible()
  await expect(preview.getByText('対象のシステム')).toBeVisible()
  await expect(preview.getByText('申請の理由')).toBeVisible()
})

test('an agent is kept out of the admin screens', async ({ page, signIn }) => {
  await signIn('network.lead', 'admin/users')

  await expect(page).toHaveURL(/\/work$/)
  await expect(page.getByRole('link', { name: 'ユーザー', exact: true })).toHaveCount(0)
  await expect(page.getByRole('link', { name: 'サービス', exact: true })).toBeVisible()
})

test('an admin sets the business hours and holidays of a new department', async ({
  page,
  signIn,
}) => {
  const department = `営業時間の確認 ${String(Date.now() % 1_000_000)}`
  await signIn('admin', 'departments')
  await page.getByRole('button', { name: '主管部を追加' }).click()
  await page.getByLabel('主管部の名前').fill(department)
  await page.getByRole('button', { name: '保存' }).click()
  const item = page
    .getByRole('listitem')
    .filter({ has: page.getByRole('heading', { name: department }) })
  await item.getByRole('button', { name: '営業時間', exact: true }).click()
  const calendar = page.getByRole('region', { name: `${department} の営業時間` })

  await expect(calendar.getByLabel('タイムゾーン')).toHaveValue('Asia/Tokyo')
  const saturday = calendar.locator('[data-test="working-day"]', { hasText: '土曜日' })
  await expect(saturday.getByText('休業')).toBeVisible()
  await saturday.getByRole('checkbox').check()
  await saturday.getByLabel('開始').fill('10:00')
  await saturday.getByLabel('終了').fill('15:00')
  await calendar.getByRole('button', { name: '休日を追加' }).click()
  await calendar.getByLabel('日付').fill('2026-12-31')
  await calendar.getByLabel('休日の名前').fill('大晦日')
  await calendar.getByRole('button', { name: '保存' }).click()
  await expect(statusMessage(calendar)).toHaveText('保存しました')

  await page.reload()
  await item.getByRole('button', { name: '営業時間', exact: true }).click()
  await expect(saturday.getByLabel('開始')).toHaveValue('10:00')
  await expect(saturday.getByLabel('終了')).toHaveValue('15:00')
  await expect(calendar.getByLabel('休日の名前')).toHaveValue('大晦日')
})

test('an admin tightens an SLA goal of a new service', async ({ page, signIn }) => {
  const key = `SLA${String(Date.now() % 1_000_000)}`
  await signIn('admin', 'services')
  await page.getByRole('button', { name: 'サービスを追加' }).click()
  await page.getByLabel('名前').fill('SLA の確認')
  await page.getByLabel('キー').fill(key)
  await page.getByLabel('主管部').selectOption('ネットワーク部')
  await page.getByRole('button', { name: '作成' }).click()
  await expect(page).toHaveURL(new RegExp(`/services/${key}\\?section=requestTypes$`))
  await page.getByRole('link', { name: 'SLA' }).click()

  const goal = page.getByLabel('中 の解決の目標 (時間)')
  await expect(goal).toHaveValue('16')
  await goal.fill('8')
  const goals = page.locator('form').filter({ has: goal })
  await goals.getByRole('button', { name: '保存' }).click()
  await expect(statusMessage(goals)).toHaveText('保存しました')

  await page.reload()
  await expect(goal).toHaveValue('8')
})

test('an admin gives one request type its own SLA goal', async ({ page, signIn }) => {
  const key = `SLT${String(Date.now() % 1_000_000)}`
  await signIn('admin', 'services')
  await page.getByRole('button', { name: 'サービスを追加' }).click()
  await page.getByLabel('名前').fill('種類ごとの SLA')
  await page.getByLabel('キー').fill(key)
  await page.getByLabel('主管部').selectOption('ネットワーク部')
  await page.getByRole('button', { name: '作成' }).click()
  await page.getByRole('button', { name: /リクエストタイプを追加/ }).click()
  await page.getByLabel('リクエストタイプ名').fill('サーバー停止')
  await page.getByRole('button', { name: '保存' }).click()
  await expect(page.getByRole('button', { name: /サーバー停止/ })).toBeVisible()
  await page.getByRole('link', { name: 'SLA' }).click()

  await page.getByLabel('目標を決める対象').selectOption({ label: 'サーバー停止' })
  const goal = page.getByLabel('中 の解決の目標 (時間)')
  await expect(goal).toHaveValue('')
  await expect(goal).toHaveAttribute('placeholder', '16')
  await goal.fill('2')
  await page.getByRole('button', { name: '保存' }).click()
  await expect(statusMessage(page)).toHaveText('保存しました')

  await page.reload()
  await page.getByLabel('目標を決める対象').selectOption({ label: 'サーバー停止' })
  await expect(goal).toHaveValue('2')
  await page.getByLabel('目標を決める対象').selectOption({ label: 'サービス全体' })
  await expect(goal).toHaveValue('16')
})
