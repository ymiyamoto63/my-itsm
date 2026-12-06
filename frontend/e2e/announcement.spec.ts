import { expect, signOut, test } from './fixtures'

test('an admin posts an outage notice that customers see until it is removed', async ({
  page,
  signIn,
}) => {
  const title = `VPN がつながりにくくなっています ${String(Date.now())}`
  await signIn('admin', 'admin/announcements')
  await page.getByRole('button', { name: 'お知らせを追加' }).click()
  await page.getByLabel('見出し').fill(title)
  await page.getByLabel('本文').fill('復旧まで、急ぎの依頼は電話でお知らせください。')
  await page.getByLabel('種類').selectOption({ label: '障害' })
  await page.getByLabel('出す場所').selectOption({ label: 'ネットワーク' })
  await page.getByRole('button', { name: '保存' }).click()
  const item = page.getByRole('listitem').filter({ hasText: title })
  await expect(item).toContainText('障害 · NET · ')
  await expect(item).toContainText('表示中')
  await signOut(page)

  await signIn('customer', 'portal/NET')
  const banner = page.getByRole('region', { name: 'お知らせ' })
  await expect(banner.getByRole('heading', { name: title })).toBeVisible()
  await expect(banner).toContainText('復旧まで、急ぎの依頼は電話でお知らせください。')
  await page.goto('portal/CLD')
  await expect(page.getByRole('heading', { name: title })).toHaveCount(0)

  await page.goto('status')
  const network = page
    .getByRole('region', { name: 'サービス', exact: true })
    .getByRole('listitem', { name: 'ネットワーク' })
  await expect(network).toContainText('障害')
  await expect(network).toContainText(title)
  await page.goto('')
  await expect(page.getByRole('region', { name: 'サービスの稼働状況' })).toContainText(
    'ネットワーク',
  )
  await page.getByRole('button', { name: /^お知らせ/ }).click()
  await expect(page.getByRole('dialog')).toContainText(`障害 · ネットワーク`)
  await expect(page.getByRole('dialog')).toContainText(title)
  await page.keyboard.press('Escape')
  await signOut(page)

  await signIn('admin', 'admin/announcements')
  page.once('dialog', (dialog) => dialog.accept())
  await page.getByRole('button', { name: `${title} を削除` }).click()
  await expect(page.getByRole('heading', { name: title })).toHaveCount(0)
})
