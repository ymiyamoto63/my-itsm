import { expect, test } from './fixtures'

test('the lead of a department changes the settings of its services only', async ({
  page,
  signIn,
}) => {
  const name = `回線の増設 ${String(Date.now())}`
  await signIn('agent', 'admin/services')
  await expect(page.getByRole('button', { name: '新しいサービス' })).toHaveCount(0)
  await expect(page.getByRole('link', { name: /クラウド基盤/ })).toHaveCount(0)
  await page.getByRole('link', { name: /ネットワーク/ }).click()
  await page.getByRole('button', { name: /新しいリクエストタイプ/ }).click()
  await page.getByLabel('リクエストタイプ名').fill(name)
  await page.getByRole('button', { name: '保存' }).click()
  await expect(page.getByRole('button', { name: new RegExp(name) })).toBeVisible()

  await page.goto('admin/services/CLD')
  await expect(
    page.getByText('このサービスの設定は、管理者と主管部の責任者だけが変えられます。'),
  ).toBeVisible()
})
