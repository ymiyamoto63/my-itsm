import { expect, signOut, test } from './fixtures'

test('agents of different departments see and change only what their departments own', async ({
  page,
  signIn,
}) => {
  await signIn('cloud.regular', 'services')
  await expect(page.getByRole('link', { name: 'クラウド基盤', exact: true })).toBeVisible()
  await expect(page.getByRole('link', { name: 'ネットワーク', exact: true })).toHaveCount(0)
  await expect(page.getByRole('link', { name: 'セキュリティ', exact: true })).toHaveCount(0)
  await page.getByRole('link', { name: 'クラウド基盤', exact: true }).click()
  const cloudTabs = page.getByRole('navigation', { name: 'サービスの設定' })
  await expect(cloudTabs.getByRole('link', { name: '資産' })).toBeVisible()
  await expect(cloudTabs.getByRole('link', { name: 'リクエストタイプ' })).toHaveCount(0)
  await page.goto('departments')
  await expect(page.getByRole('heading', { name: 'クラウド部' })).toBeVisible()
  await expect(page.getByRole('button', { name: /を編集$/ })).toHaveCount(0)
  await signOut(page)

  await signIn('security.lead', 'services')
  await expect(page.getByRole('link', { name: 'セキュリティ', exact: true })).toBeVisible()
  await expect(page.getByRole('link', { name: 'クラウド基盤', exact: true })).toHaveCount(0)
  await page.getByRole('link', { name: 'セキュリティ', exact: true }).click()
  const securityTabs = page.getByRole('navigation', { name: 'サービスの設定' })
  await expect(securityTabs.getByRole('link', { name: 'リクエストタイプ' })).toBeVisible()
  await page.goto('departments')
  await expect(page.getByRole('button', { name: 'セキュリティ部 を編集' })).toBeVisible()
  await expect(page.getByRole('button', { name: 'クラウド部 を編集' })).toHaveCount(0)
  await expect(page.getByRole('button', { name: 'ネットワーク部 を編集' })).toHaveCount(0)
})
