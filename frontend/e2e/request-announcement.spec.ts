import { expect, signOut, test, confirmIn, openSection } from './fixtures'

test('an admin announces an outage from the incident and customers see it on the status page', async ({
  page,
  signIn,
}) => {
  const summary = `拠点の回線が切れた ${String(Date.now())}`
  await signIn('customer', 'portal/NET')
  await page.getByRole('link', { name: /通信の障害/ }).click()
  await page.getByLabel('件名').fill(summary)
  await page.getByLabel('影響の大きさ').selectOption('全社')
  await page.getByLabel('止まっている業務').fill('拠点からの通信')
  await page.getByRole('button', { name: '送信' }).click()
  await expect(page).toHaveURL(/\/requests\/NET-\d+$/)
  const key = page.url().split('/').at(-1) ?? ''
  await signOut(page)

  await signIn('admin', `queue/${key}`)
  const card = page.getByRole('region', { name: 'お客様へのお知らせ' })
  await openSection(page, 'お客様へのお知らせ')
  await expect(card).toContainText('まだお知らせを出していません。')
  await card.getByRole('button', { name: 'お知らせを作る' }).click()
  await expect(card.getByLabel('見出し')).toHaveValue(summary)
  await expect(card.getByLabel('種類')).toHaveValue('OUTAGE')
  await card.getByRole('button', { name: '保存' }).click()
  await expect(card.getByRole('listitem')).toContainText(summary)
  await signOut(page)

  await signIn('customer', 'status')
  await expect(page.getByRole('listitem', { name: 'ネットワーク' })).toContainText(summary)
  await signOut(page)

  await signIn('admin', 'admin/announcements')
  await page.getByRole('button', { name: `${summary} を削除` }).click()
  await confirmIn(page, '削除')
  await expect(page.getByRole('heading', { name: summary })).toHaveCount(0)
})
