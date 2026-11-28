import { expect, test } from './fixtures'

test('an admin edits a request type and previews the portal form', async ({ page, signIn }) => {
  await signIn('admin')

  await page.getByRole('link', { name: '管理' }).click()
  await page.getByRole('link', { name: /IT ヘルプデスク/ }).click()
  await page.getByRole('button', { name: /アカウントの申請/ }).click()

  const preview = page.locator('[inert]')
  await expect(preview.getByText('要約')).toBeVisible()
  await expect(preview.getByText('対象のシステム')).toBeVisible()
  await expect(preview.getByText('申請の理由')).toBeVisible()
})

test('an agent is kept out of the admin screens', async ({ page, signIn }) => {
  await signIn('agent', '/admin/projects')

  await expect(page).toHaveURL(/\/$/)
  await expect(page.getByRole('link', { name: '管理' })).toHaveCount(0)
})
