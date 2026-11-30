import { expect, test } from './fixtures'

test('an agent raises a request for a customer who then sees it as their own', async ({
  page,
  signIn,
}) => {
  const summary = `電話での受付 ${String(Date.now())}`
  await signIn('agent', '/queue')
  await page.getByRole('link', { name: '代わりに依頼を出す' }).click()
  await page.getByLabel('プロジェクト').selectOption({ label: 'IT ヘルプデスク' })
  await page.getByLabel('リクエストタイプ').selectOption({ label: 'PC・ソフトウェアのトラブル' })
  await page
    .getByRole('searchbox', { name: 'お客様を名前かメールアドレスで探す' })
    .fill('customer@')
  await page.getByRole('button', { name: /customer@example\.com/ }).click()
  await expect(page.getByText(/報告者: .*customer@example\.com/)).toBeVisible()
  await page.getByLabel('要約').fill(summary)
  await page.getByLabel('影響の大きさ').selectOption('自分だけ')
  await page.getByRole('button', { name: '依頼を出す' }).click()
  await expect(page).toHaveURL(/\/queue\/IT-\d+$/)
  await expect(page.getByRole('heading', { name: summary })).toBeVisible()
  await page.getByRole('button', { name: 'ログアウト' }).click()

  await signIn('customer', '/requests')
  await expect(page.getByRole('link', { name: summary })).toBeVisible()
})
