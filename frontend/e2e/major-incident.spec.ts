import { expect, test } from './fixtures'

test('an agent declares a major incident, resolves it and leaves a review', async ({
  page,
  signIn,
}) => {
  const summary = `全社でメールが届かない ${String(Date.now())}`
  await signIn('customer', '/portal/IT')
  await page.getByRole('link', { name: /PC・ソフトウェアのトラブル/ }).click()
  await page.getByLabel('要約').fill(summary)
  await page.getByLabel('影響の大きさ').selectOption('全社')
  await page.getByLabel('止まっている業務').fill('メールの送受信')
  await page.getByRole('button', { name: '送信' }).click()
  await expect(page).toHaveURL(/\/requests\/IT-\d+$/)
  const key = page.url().split('/').at(-1) ?? ''
  await page.getByRole('button', { name: 'ログアウト' }).click()

  await signIn('agent', `/queue/${key}`)
  const card = page.getByRole('region', { name: '重大インシデント', exact: true })
  page.once('dialog', (dialog) => dialog.accept())
  await card.getByRole('button', { name: '重大インシデントとして宣言' }).click()
  await expect(card).toContainText('に宣言')
  const banner = page.getByRole('region', { name: '対応中の重大インシデント' })
  await expect(banner.getByRole('link', { name: `${key} ${summary}` })).toBeVisible()

  await page.getByRole('button', { name: '解決済み' }).click()
  await card.getByLabel('原因').fill('メールの中継サーバーの証明書が切れていた')
  await card.getByLabel('対策').fill('証明書の期限を監視し、30 日前に知らせる')
  await card.getByRole('button', { name: '振り返りを保存' }).click()
  await expect(card).toContainText('に保存')
  await expect(banner.getByRole('link', { name: `${key} ${summary}` })).toHaveCount(0)

  await page.getByRole('link', { name: '重大インシデント', exact: true }).click()
  const item = page.getByRole('listitem').filter({ hasText: summary })
  await expect(item).toContainText('振り返り済み')
  await expect(item).toContainText('メールの中継サーバーの証明書が切れていた')
})
