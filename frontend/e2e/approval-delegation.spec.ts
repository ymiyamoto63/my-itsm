import { expect, statusMessage, test } from './fixtures'

test('a staff member asks a colleague to approve while away and clears it on return', async ({
  page,
  signIn,
}) => {
  await signIn('security.lead', 'approvals')
  const card = page.getByRole('region', { name: '承認の代理' })
  await card
    .getByRole('textbox', { name: '代理のスタッフのメールアドレス' })
    .fill('cloud.regular@example.com')
  await card.getByRole('button', { name: '代理を頼む' }).click()
  await expect(statusMessage(card)).toContainText('さんが代理で承認できます。')

  await page.reload()
  await expect(statusMessage(card)).toContainText('さんが代理で承認できます。')
  await card.getByRole('button', { name: '代理を解除する' }).click()
  await expect(card.getByRole('button', { name: '代理を頼む' })).toBeVisible()
})
