import { expect, signOut, test, openSection } from './fixtures'

test('an admin adds staff fields, an agent fills them in and the customer never sees them', async ({
  page,
  signIn,
}) => {
  const key = `SF${String(Date.now() % 1_000_000)}`
  await signIn('admin', 'services')
  await page.getByRole('button', { name: 'サービスを追加' }).click()
  await page.getByLabel('名前').fill('スタッフ用の項目のサービス')
  await page.getByLabel('キー').fill(key)
  await page.getByLabel('主管部').selectOption('システム管理部')
  await page.getByRole('button', { name: '作成' }).click()
  await page.getByRole('button', { name: /リクエストタイプを追加/ }).click()
  await page.getByLabel('リクエストタイプ名').fill('契約の相談')
  await page.getByRole('button', { name: '保存' }).click()
  await expect(page.getByRole('button', { name: /契約の相談/ })).toBeVisible()

  await page.getByRole('link', { name: 'スタッフ用の項目' }).click()
  await page.getByRole('button', { name: '項目を追加' }).click()
  await page.getByLabel('項目の名前').fill('契約番号')
  await page.getByRole('button', { name: '項目を追加' }).click()
  const impact = page.locator('[data-test="staff-field-row"]').nth(1)
  await impact.getByLabel('項目の名前').fill('影響度')
  await impact.getByLabel('種類').selectOption({ label: '選択肢' })
  await impact.getByLabel('選択肢 (1 行に 1 つ)').fill('高\n低')
  await page.getByRole('button', { name: '項目を追加' }).click()
  const checked = page.locator('[data-test="staff-field-row"]').nth(2)
  await checked.getByLabel('項目の名前').fill('上長に確認済み')
  await checked.getByLabel('種類').selectOption({ label: 'チェックボックス' })
  await page.getByRole('button', { name: '項目を追加' }).click()
  const teams = page.locator('[data-test="staff-field-row"]').nth(3)
  await teams.getByLabel('項目の名前').fill('関わるチーム')
  await teams.getByLabel('種類').selectOption({ label: '複数選択' })
  await teams.getByLabel('選択肢 (1 行に 1 つ)').fill('法務\n経理\n営業')
  await page.getByRole('button', { name: '項目を追加' }).click()
  const second = page.locator('[data-test="staff-field-row"]').nth(4)
  await second.getByLabel('項目の名前').fill('二次対応')
  await second.getByLabel('種類').selectOption({ label: 'ユーザー' })
  await page.getByRole('button', { name: '保存' }).click()
  await expect(page.getByRole('status')).toHaveText('保存しました。')
  await signOut(page)

  await signIn('customer', `portal/${key}`)
  await page.getByRole('link', { name: /契約の相談/ }).click()
  await page.getByLabel('要約').fill('契約を延長したい')
  await page.getByRole('button', { name: '送信' }).click()
  await expect(page.getByText('契約を延長したい')).toBeVisible()
  const requestKey = page.url().split('/').at(-1) ?? ''
  await signOut(page)

  await signIn('agent', `queue/${requestKey}`)
  const card = page.getByRole('region', { name: 'スタッフ用の項目' })
  await openSection(page, 'スタッフ用の項目')
  const answered = () =>
    page.waitForResponse(
      (response) =>
        response.request().method() === 'PUT' && response.url().includes('/staff-fields/'),
    )
  await card.getByLabel('契約番号').fill('C-2026-001')
  let saved = answered()
  await card.getByLabel('契約番号').blur()
  await saved
  saved = answered()
  await card.getByLabel('影響度').selectOption('高')
  await saved
  saved = answered()
  await card.getByLabel('上長に確認済み').check()
  await saved
  saved = answered()
  await card.getByRole('group', { name: '関わるチーム' }).getByLabel('営業').check()
  await saved
  saved = answered()
  await card.getByRole('group', { name: '関わるチーム' }).getByLabel('法務').check()
  await saved
  saved = answered()
  await card.getByLabel('二次対応').selectOption({ label: '管理者 太郎' })
  await saved
  await page.reload()
  await expect(card.getByLabel('契約番号')).toHaveValue('C-2026-001')
  await expect(card.getByLabel('影響度')).toHaveValue('高')
  await expect(card.getByLabel('上長に確認済み')).toBeChecked()
  await expect(card.getByRole('group', { name: '関わるチーム' }).getByLabel('法務')).toBeChecked()
  await expect(card.getByRole('group', { name: '関わるチーム' }).getByLabel('営業')).toBeChecked()
  await expect(
    card.getByRole('group', { name: '関わるチーム' }).getByLabel('経理'),
  ).not.toBeChecked()
  await expect(card.getByLabel('二次対応').locator('option:checked')).toHaveText('管理者 太郎')
  await signOut(page)

  await signIn('customer', `requests/${requestKey}`)
  await expect(page.getByText('契約を延長したい')).toBeVisible()
  await expect(page.getByText('C-2026-001')).toHaveCount(0)
  await expect(page.getByText('スタッフ用の項目')).toHaveCount(0)
})
