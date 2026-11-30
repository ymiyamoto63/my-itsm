import { expect, test } from './fixtures'

test('a customer answers date, number and checkbox fields and sees them in the request', async ({
  page,
  signIn,
}) => {
  const key = `FK${String(Date.now() % 1_000_000)}`
  await signIn('admin', '/admin/projects')
  await page.getByRole('button', { name: '新しいプロジェクト' }).click()
  await page.getByLabel('名前').fill('貸し出しの窓口')
  await page.getByLabel('キー').fill(key)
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
  await page.getByRole('button', { name: 'ログアウト' }).click()

  await signIn('customer', `/portal/${key}`)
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
