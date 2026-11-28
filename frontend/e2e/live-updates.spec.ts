import { expect, test } from './fixtures'

test('the queue and the request page update without reloading', async ({
  page,
  signIn,
  browser,
}) => {
  const summary = `プリンターが動かない ${String(Date.now())}`
  await signIn('agent', '/queue?view=unassigned')
  await expect(page.getByRole('heading', { name: 'キュー' })).toBeVisible()

  const customerContext = await browser.newContext()
  const customer = await customerContext.newPage()
  await customer.goto('/portal/IT')
  await customer.getByLabel('メールアドレス').fill('customer@example.com')
  await customer.getByLabel('パスワード').fill('password')
  await customer.getByRole('button', { name: 'ログイン' }).click()
  await customer.getByRole('link', { name: /PC・ソフトウェアのトラブル/ }).click()
  await customer.getByLabel('要約').fill(summary)
  await customer.getByLabel('影響の大きさ').selectOption('自分だけ')
  await customer.getByRole('button', { name: '送信' }).click()
  await expect(customer).toHaveURL(/\/requests\/IT-\d+$/)

  await page.getByRole('link', { name: summary }).click()
  await page.getByRole('textbox', { name: '返信' }).fill('再起動してみてください')
  await page.getByRole('button', { name: '返信する' }).click()

  await expect(customer.getByText('再起動してみてください')).toBeVisible()
  await customer.getByRole('textbox', { name: '返信' }).fill('直りました')
  await customer.getByRole('button', { name: '返信する' }).click()

  await expect(page.getByText('直りました')).toBeVisible()
  await customerContext.close()
})
