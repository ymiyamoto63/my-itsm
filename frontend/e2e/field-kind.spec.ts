import { expect, signOut, test } from './fixtures'

test('a customer answers date, number and checkbox fields and sees them in the request', async ({
  page,
  signIn,
}) => {
  const key = `FK${String(Date.now() % 1_000_000)}`
  await signIn('admin', 'admin/support-desks')
  await page.getByRole('button', { name: '新しいサポート窓口' }).click()
  await page.getByLabel('名前').fill('貸し出しのサポート窓口')
  await page.getByLabel('キー').fill(key)
  await page.getByLabel('主管部').selectOption('ネットワーク部')
  await page.getByRole('button', { name: '作成' }).click()
  await page.getByRole('button', { name: /新しいリクエストタイプ/ }).click()
  await page.getByLabel('リクエストタイプ名').fill('PC の貸し出し')
  const rows = page.locator('[data-test="field-row"]')
  const fields = [
    ['返却日', '日付'],
    ['台数', '数値'],
    ['規約に同意する', 'チェックボックス'],
  ] as const
  for (const [index, [label, kind]] of fields.entries()) {
    await page.getByRole('button', { name: '項目を追加' }).click()
    await rows.nth(index).locator('[data-test="field-label"]').fill(label)
    await rows.nth(index).locator('[data-test="field-kind"]').selectOption({ label: kind })
  }
  await rows.nth(2).getByLabel('必須').check()
  await page.getByRole('button', { name: '保存' }).click()
  await expect(page.getByRole('button', { name: /PC の貸し出し/ })).toBeVisible()
  await signOut(page)

  await signIn('customer', `portal/${key}`)
  await page.getByRole('link', { name: /PC の貸し出し/ }).click()
  await page.getByLabel('要約').fill('出張用に借りたい')
  await page.getByLabel('返却日').fill('2026-12-24')
  await page.getByLabel('台数').fill('1,000')
  await page.getByRole('button', { name: '送信' }).click()
  await expect(page.getByText('入力してください。')).toBeVisible()
  await page.getByLabel('規約に同意する').check()
  await page.getByRole('button', { name: '送信' }).click()

  await expect(page).toHaveURL(new RegExp(`/requests/${key}-\\d+$`))
  const answers = page.locator('dl')
  await expect(answers.getByText('2026/12/24')).toBeVisible()
  await expect(answers.getByText('1000')).toBeVisible()
  await expect(answers.getByText('はい')).toBeVisible()
})

test('a customer picks several sites and answers the question one of them calls for', async ({
  page,
  signIn,
}) => {
  const key = `MS${String(Date.now() % 1_000_000)}`
  await signIn('admin', 'admin/support-desks')
  await page.getByRole('button', { name: '新しいサポート窓口' }).click()
  await page.getByLabel('名前').fill('拠点のサポート窓口')
  await page.getByLabel('キー').fill(key)
  await page.getByLabel('主管部').selectOption('ネットワーク部')
  await page.getByRole('button', { name: '作成' }).click()
  await page.getByRole('button', { name: /新しいリクエストタイプ/ }).click()
  await page.getByLabel('リクエストタイプ名').fill('停電の報告')
  const rows = page.locator('[data-test="field-row"]')
  await page.getByRole('button', { name: '項目を追加' }).click()
  await rows.nth(0).locator('[data-test="field-label"]').fill('止まった拠点')
  await rows.nth(0).locator('[data-test="field-kind"]').selectOption({ label: '複数選択' })
  await rows.nth(0).locator('[data-test="field-options"]').fill('東京\n大阪\n福岡')
  await page.getByRole('button', { name: '項目を追加' }).click()
  await rows.nth(1).locator('[data-test="field-label"]').fill('大阪のフロア')
  await rows
    .nth(1)
    .getByLabel('表示する条件')
    .selectOption({ label: '「止まった拠点」が「大阪」のとき' })
  await page.getByRole('button', { name: '保存' }).click()
  await expect(page.getByRole('button', { name: /停電の報告/ })).toBeVisible()
  await signOut(page)

  await signIn('customer', `portal/${key}`)
  await page.getByRole('link', { name: /停電の報告/ }).click()
  await page.getByLabel('要約').fill('照明が消えた')
  const sites = page.getByRole('group', { name: '止まった拠点' })
  await sites.getByLabel('福岡').check()
  await expect(page.getByLabel('大阪のフロア')).toHaveCount(0)
  await sites.getByLabel('大阪').check()
  await page.getByLabel('大阪のフロア').fill('3F')
  await page.getByRole('button', { name: '送信' }).click()

  await expect(page).toHaveURL(new RegExp(`/requests/${key}-\\d+$`))
  const answers = page.locator('dl')
  await expect(answers.getByText('大阪、福岡')).toBeVisible()
  await expect(answers.getByText('3F')).toBeVisible()
})

test('a user field is offered for staff fields but not for the portal form', async ({
  page,
  signIn,
}) => {
  await signIn('admin', 'admin/support-desks')
  await page.getByRole('link', { name: /ネットワーク サポート窓口/ }).click()
  await page.getByRole('button', { name: /新しいリクエストタイプ/ }).click()
  await page.getByRole('button', { name: '項目を追加' }).click()
  const kind = page.locator('[data-test="field-row"]').first().locator('[data-test="field-kind"]')
  await expect(kind.getByRole('option', { name: '日付' })).toHaveCount(1)
  await expect(kind.getByRole('option', { name: 'ユーザー' })).toHaveCount(0)
})
