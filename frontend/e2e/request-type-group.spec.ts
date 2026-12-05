import { expect, signOut, test } from './fixtures'

test('an admin groups request types and the customer picks one by its group', async ({
  page,
  signIn,
}) => {
  const key = `RG${String(Date.now() % 1_000_000)}`
  await signIn('admin', 'admin/support-desks')
  await page.getByRole('button', { name: '新しいサポート窓口' }).click()
  await page.getByLabel('名前').fill('グループのサポート窓口')
  await page.getByLabel('キー').fill(key)
  await page.getByLabel('主管部').selectOption('システム管理部')
  await page.getByRole('button', { name: '作成' }).click()
  for (const [name, group] of [
    ['ノート PC の故障', '機器'],
    ['パスワードの再設定', 'アカウント'],
    ['プリンターの故障', '機器'],
    ['そのほかの相談', ''],
  ] as const) {
    await page.getByRole('button', { name: /新しいリクエストタイプ/ }).click()
    await page.getByLabel('リクエストタイプ名').fill(name)
    await page.getByLabel('グループ').fill(group)
    await page.getByRole('button', { name: '保存' }).click()
    await expect(page.getByRole('button', { name: new RegExp(name) })).toBeVisible()
  }
  await signOut(page)

  await signIn('customer', `portal/${key}`)
  await expect(page.getByRole('heading', { level: 3 })).toHaveText(['機器', 'アカウント', 'その他'])
  await expect(page.getByRole('region', { name: '機器' }).getByRole('link')).toHaveText([
    /ノート PC の故障/,
    /プリンターの故障/,
  ])
  const filter = page.getByRole('group', { name: 'グループで絞り込む' })
  await filter.getByRole('button', { name: 'アカウント' }).click()
  await expect(page.getByRole('link', { name: /の故障/ })).toHaveCount(0)
  await filter.getByRole('button', { name: 'すべて' }).click()
  await expect(page.getByRole('link', { name: /の故障/ })).toHaveCount(2)
  await filter.getByRole('button', { name: 'その他' }).click()
  await page.getByRole('link', { name: /そのほかの相談/ }).click()
  await expect(page.getByLabel('要約')).toBeVisible()
})
