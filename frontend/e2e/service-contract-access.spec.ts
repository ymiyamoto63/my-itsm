import { contractService, createService, expect, signOut, test } from './fixtures'

test('customers use a service only after their company contracts it', async ({ page, signIn }) => {
  const name = `ファイアウォールの運用 ${String(Date.now())}`
  await signIn('admin', '')
  await createService(page, name)
  await signOut(page)

  await signIn('customer', '')
  await expect(page.getByRole('link', { name: /このシステムへの問い合わせ/ }).first()).toBeVisible()
  await expect(page.getByRole('link', { name: new RegExp(name) })).toHaveCount(0)
  await signOut(page)

  await signIn('admin', '')
  await contractService(page, name)
  await signOut(page)

  await signIn('customer', '')
  await page.getByRole('link', { name: new RegExp(name) }).click()
  await expect(page.getByRole('heading', { name })).toBeVisible()
})
