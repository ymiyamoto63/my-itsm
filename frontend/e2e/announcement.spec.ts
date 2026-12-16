import { confirmIn, expect, signOut, statusMessage, test } from './fixtures'
import { requirement } from './requirement'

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
  await page.getByRole('button', { name: `${title} を削除` }).click()
  await confirmIn(page, '削除')
  await expect(page.getByRole('heading', { name: title })).toHaveCount(0)
})

test('an outage notice shows only to the customers it names', async ({ page, signIn }) => {
  const title = `回線の障害 ${String(Date.now())}`
  await signIn('admin', 'admin/announcements')
  await page.getByRole('button', { name: 'お知らせを追加' }).click()
  await page.getByLabel('見出し').fill(title)
  await page.getByLabel('種類').selectOption({ label: '障害' })
  await page.getByLabel('出す場所').selectOption({ label: 'ネットワーク' })
  await page.getByRole('checkbox', { name: 'サンプル工業 / サンプル工業', exact: true }).check()
  await page.getByRole('button', { name: '保存' }).click()
  const item = page.getByRole('listitem').filter({ hasText: title })
  await expect(item).toContainText('見せる顧客: サンプル工業 / サンプル工業')
  await signOut(page)

  await signIn('customer', 'status')
  await expect(page.getByRole('listitem', { name: 'ネットワーク' })).not.toContainText(title)
  await signOut(page)

  await signIn('admin', 'admin/announcements')
  await page.getByRole('button', { name: `${title} を編集` }).click()
  await page.getByLabel('資産から顧客を足す').fill('PC-0001')
  await page.getByRole('button', { name: 'PC-0001 の顧客を足す' }).click()
  await expect(
    page.getByRole('checkbox', { name: 'サンプル商事 / サンプル商事', exact: true }),
  ).toBeChecked()
  await page.getByRole('button', { name: '保存' }).click()
  await expect(item).toContainText('サンプル商事 / サンプル商事')
  await signOut(page)

  await signIn('customer', 'status')
  await expect(page.getByRole('listitem', { name: 'ネットワーク' })).toContainText(title)
  await signOut(page)

  await signIn('admin', 'admin/announcements')
  await page.getByRole('button', { name: `${title} を削除` }).click()
  await confirmIn(page, '削除')
  await expect(page.getByRole('heading', { name: title })).toHaveCount(0)
})

test('an admin mails a maintenance notice to the customers of the service', async ({
  page,
  signIn,
}) => {
  const title = `メールで知らせる工事 ${String(Date.now())}`
  await signIn('admin', 'admin/announcements')
  await page.getByRole('button', { name: 'お知らせを追加' }).click()
  await page.getByLabel('見出し').fill(title)
  await page.getByLabel('種類').selectOption({ label: 'メンテナンス' })
  await page.getByLabel('出す場所').selectOption({ label: 'ネットワーク' })
  await page.getByRole('button', { name: '保存' }).click()
  const item = page.getByRole('listitem').filter({ hasText: title })

  await item.getByRole('button', { name: `${title} をメールで知らせる` }).click()
  await confirmIn(page, 'メールで知らせる')
  await expect(statusMessage(item)).toContainText(/\d+ 人にメールで送りました。/)
  await expect(item).toContainText('メールで知らせた日時')

  await page.getByRole('button', { name: `${title} を削除` }).click()
  await confirmIn(page, '削除')
  await expect(page.getByRole('heading', { name: title })).toHaveCount(0)
})

test(
  'a lead of the owning department announces work on the own service',
  requirement(
    'R62-1-4',
    '責任者はメニューの「お知らせの管理」から、自部門のサービスにだけお知らせを出せる',
  ),
  async ({ page, signIn }) => {
    const title = `回線の工事 ${String(Date.now())}`
    await signIn('network.lead', 'my-work')
    await page.getByRole('link', { name: 'お知らせの管理' }).first().click()
    await page.getByRole('button', { name: 'お知らせを追加' }).click()
    const scope = page.getByLabel('出す場所')
    await expect(scope.getByRole('option', { name: 'ヘルプセンター全体' })).toHaveCount(0)
    await expect(scope.getByRole('option', { name: 'クラウド基盤' })).toHaveCount(0)
    await scope.selectOption({ label: 'ネットワーク' })
    await page.getByLabel('見出し').fill(title)
    await page.getByRole('button', { name: '保存' }).click()
    await expect(page.getByRole('listitem').filter({ hasText: title })).toContainText('NET')
    await page.getByRole('button', { name: `${title} を削除` }).click()
    await confirmIn(page, '削除')
    await expect(page.getByRole('heading', { name: title })).toHaveCount(0)
  },
)
