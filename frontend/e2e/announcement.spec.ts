import { expect, test } from './fixtures'

test('an admin posts an outage notice that customers see until it is removed', async ({
  page,
  signIn,
}) => {
  const title = `メールが届きにくくなっています ${String(Date.now())}`
  await signIn('admin', '/admin/announcements')
  await page.getByRole('button', { name: 'お知らせを追加' }).click()
  await page.getByLabel('見出し').fill(title)
  await page.getByLabel('本文').fill('復旧まで、急ぎの依頼は電話でお知らせください。')
  await page.getByLabel('種類').selectOption({ label: '障害' })
  await page.getByLabel('出す場所').selectOption({ label: 'IT ヘルプデスク' })
  await page.getByRole('button', { name: '保存' }).click()
  const item = page.getByRole('listitem').filter({ hasText: title })
  await expect(item).toContainText('障害 · IT · ')
  await expect(item).toContainText('表示中')
  await page.getByRole('button', { name: 'ログアウト' }).click()

  await signIn('customer', '/portal/IT')
  const banner = page.getByRole('region', { name: 'お知らせ' })
  await expect(banner.getByRole('heading', { name: title })).toBeVisible()
  await expect(banner).toContainText('復旧まで、急ぎの依頼は電話でお知らせください。')
  await page.goto('/portal/GA')
  await expect(page.getByRole('heading', { name: title })).toHaveCount(0)
  await page.getByRole('button', { name: 'ログアウト' }).click()

  await signIn('admin', '/admin/announcements')
  page.once('dialog', (dialog) => dialog.accept())
  await page.getByRole('button', { name: `${title} を削除` }).click()
  await expect(page.getByRole('heading', { name: title })).toHaveCount(0)
})
