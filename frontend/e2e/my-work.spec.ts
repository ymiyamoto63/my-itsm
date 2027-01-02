import { expect, signOut, test } from './fixtures'

test('staff land on their own work and customers on the help center', async ({ page, signIn }) => {
  await signIn('network.lead')
  await expect(page.getByRole('heading', { name: '自分の仕事', level: 1 })).toBeVisible()
  const counts = page.getByRole('region', { name: '対応を待っているもの' })
  await expect(counts.getByRole('link', { name: /担当中の依頼/ })).toBeVisible()
  await counts.getByRole('link', { name: /未割り当ての依頼/ }).click()
  await expect(page).toHaveURL(/\/queue\?view=unassigned/)
  await signOut(page)

  await signIn('customer')
  await expect(page.getByRole('heading', { name: '自分の仕事' })).toHaveCount(0)
  await expect(page.getByRole('link', { name: '自分の仕事' })).toHaveCount(0)
  await signOut(page)
})

test('an agent sees the request they took on in their own work', async ({ page, signIn }) => {
  const summary = `社内の Wi-Fi が切れる ${String(Date.now())}`
  await signIn('customer', 'portal/NET')
  await page.getByRole('link', { name: /通信の障害/ }).click()
  await page.getByLabel('件名').fill(summary)
  await page.getByLabel('影響の大きさ').selectOption('自分だけ')
  await page.getByRole('button', { name: '送信' }).click()
  await expect(page).toHaveURL(/\/requests\/NET-\d+$/)
  const key = page.url().split('/').at(-1) ?? ''
  await signOut(page)

  await signIn('network.lead', `queue/${key}`)
  await page.getByRole('button', { name: '自分に割り当てる' }).click()
  await expect(page.getByRole('button', { name: '担当者', exact: true })).not.toHaveText(
    '未割り当て',
  )
  await page.getByRole('link', { name: '自分の仕事' }).click()
  const assigned = page.getByRole('region', { name: /担当中の依頼/ })
  await expect(assigned.getByRole('link', { name: new RegExp(summary) })).toBeVisible()
})
