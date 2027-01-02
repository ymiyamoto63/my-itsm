import { expect, signOut, test } from './fixtures'

test('the lead of a department changes the settings of its services only', async ({
  page,
  signIn,
}) => {
  const name = `回線の増設 ${String(Date.now())}`
  await signIn('network.lead', 'services')
  await expect(page.getByRole('button', { name: 'サービスを追加' })).toHaveCount(0)
  await page.getByRole('link', { name: 'ネットワーク', exact: true }).click()
  await page.getByRole('link', { name: 'リクエストタイプ' }).click()
  await page.getByRole('button', { name: /リクエストタイプを追加/ }).click()
  await page.getByLabel('リクエストタイプ名').fill(name)
  await page.getByRole('button', { name: '保存' }).click()
  await expect(page.getByRole('button', { name: new RegExp(name) })).toBeVisible()

  await signOut(page)

  await signIn('network.regular', 'services/NET')
  const tabs = page.getByRole('navigation', { name: 'サービスの設定' })
  await expect(tabs.getByRole('link', { name: '資産' })).toBeVisible()
  await expect(tabs.getByRole('link', { name: 'リクエストタイプ' })).toHaveCount(0)
  await expect(page.getByRole('button', { name: 'サービスを編集' })).toHaveCount(0)
  await expect(page.getByRole('combobox', { name: 'ティア' })).toHaveCount(0)
})
