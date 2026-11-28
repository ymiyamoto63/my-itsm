import { expect, test } from './fixtures'

test('customers read the articles agents publish', async ({ page, signIn }) => {
  const title = `Wi-Fi が遅いとき ${String(Date.now())}`
  await signIn('agent')
  await page.getByRole('link', { name: 'ナレッジ' }).click()
  await page.getByRole('link', { name: 'IT ヘルプデスク' }).click()
  await page.getByRole('button', { name: /新しい記事/ }).click()
  await page.getByLabel('タイトル').fill(title)
  await page
    .getByLabel('本文')
    .fill('ルーターの近くに移動してください。\n改善しなければ依頼を送ってください。')
  await page.getByRole('button', { name: '記事を作成' }).click()
  const listed = page.getByRole('button', { name: new RegExp(title) })
  await expect(listed).toContainText('下書き')
  await page.getByRole('button', { name: 'ログアウト' }).click()

  await signIn('customer', '/portal/IT')
  await expect(page.getByRole('link', { name: /VPN につながらないとき/ })).toBeVisible()
  await expect(page.getByRole('link', { name: new RegExp(title) })).toHaveCount(0)
  await page.getByRole('button', { name: 'ログアウト' }).click()

  await signIn('agent', '/knowledge/IT')
  await page.getByRole('button', { name: new RegExp(title) }).click()
  await page.getByRole('checkbox', { name: /ポータルに公開する/ }).check()
  await page.getByRole('button', { name: '保存' }).click()
  await expect(listed).toContainText('公開中')
  await page.getByRole('button', { name: 'ログアウト' }).click()

  await signIn('customer', '/portal/IT')
  await page.getByRole('link', { name: new RegExp(title) }).click()
  await expect(page.getByRole('heading', { name: title })).toBeVisible()
  await expect(page.getByText('ルーターの近くに移動してください。')).toBeVisible()
})
