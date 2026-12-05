import { expect, signOut, test } from './fixtures'

test('an admin limits a portal to contracted customers', async ({ page, signIn }) => {
  const key = `PAC${String(Date.now() % 1_000_000)}`
  const name = `人事のサポート窓口 ${key}`
  const service = `人事の相談 ${key}`
  await signIn('admin', 'admin/support-desks')
  await page.getByRole('button', { name: '新しいサポート窓口' }).click()
  await page.getByLabel('名前').fill(name)
  await page.getByLabel('キー').fill(key)
  await page.getByLabel('主管部').selectOption('ネットワーク部')
  await page.getByRole('button', { name: '作成' }).click()
  await page.getByRole('link', { name: 'ポータル' }).click()

  const access = page.getByRole('form', { name: 'ポータルを使えるお客様' })
  await access.getByLabel('契約したお客様だけ').check()
  await access.getByRole('button', { name: '保存' }).click()
  await expect(access.getByRole('status')).toHaveText('保存しました')
  await signOut(page)

  await signIn('customer', '')
  await expect(page.getByRole('link', { name: /ネットワーク サポート窓口/ }).first()).toBeVisible()
  await expect(page.getByRole('link', { name: new RegExp(name) })).toHaveCount(0)
  await signOut(page)

  await signIn('admin', 'services')
  await page.getByRole('button', { name: 'サービスを追加' }).click()
  await page.getByLabel('名前', { exact: true }).fill(service)
  await page.getByLabel('受け付けるサポート窓口').selectOption({ label: name })
  await page.getByRole('button', { name: '保存' }).click()
  await expect(page.getByRole('heading', { name: service })).toBeVisible()

  await page.goto('admin/organizations')
  await page.getByRole('button', { name: '顧客企業 サンプル商事', exact: true }).click()
  const contracts = page.getByRole('region', { name: '契約' })
  await contracts.getByRole('combobox', { name: 'サービス' }).selectOption(service)
  await contracts.getByLabel('開始日').fill('2026-01-01')
  await contracts.getByRole('button', { name: '契約を追加' }).click()
  await expect(contracts.getByRole('listitem').filter({ hasText: service })).toContainText(
    '2026-01-01 〜 期限なし',
  )
  await signOut(page)

  await signIn('customer', '')
  await page.getByRole('link', { name: new RegExp(name) }).click()
  await expect(page.getByRole('heading', { name })).toBeVisible()
})
