import { expect, test, openSection } from './fixtures'

test('a customer rates a resolved request and the agent sees the rating', async ({
  page,
  signIn,
  browser,
}) => {
  const summary = `プリンターが使えない ${String(Date.now())}`
  await signIn('customer', 'portal/NET')
  await page.getByRole('link', { name: /通信の障害/ }).click()
  await page.getByLabel('件名').fill(summary)
  await page.getByLabel('影響の大きさ').selectOption('自分だけ')
  await page.getByRole('button', { name: '送信' }).click()
  await expect(page).toHaveURL(/\/requests\/NET-\d+$/)
  const key = page.url().split('/').at(-1) ?? ''
  const card = page.getByRole('region', { name: '対応の満足度' })
  await expect(card).toHaveCount(0)

  await page.getByRole('button', { name: '解決済みにする' }).click()
  await expect(card).toBeVisible()
  await card.getByRole('radio', { name: '満足', exact: true }).click()
  await card.getByLabel('ひとこと (任意)').fill('すぐ直りました')
  await card.getByRole('button', { name: '評価を送る' }).click()
  await expect(card.getByText('評価を受け付けました')).toBeVisible()
  await card.getByRole('radio', { name: 'とても満足' }).click()
  const updated = page.waitForResponse(
    (response) => response.url().endsWith('/satisfaction') && response.request().method() === 'PUT',
  )
  await card.getByRole('button', { name: '評価を更新する' }).click()
  await updated

  await page.reload()
  await expect(card.getByRole('radio', { name: 'とても満足' })).toHaveAttribute(
    'aria-checked',
    'true',
  )

  const agentContext = await browser.newContext()
  const agent = await agentContext.newPage()
  await agent.goto(`queue/${key}`)
  await agent.getByLabel('メールアドレス').fill('network.lead@example.com')
  await agent.getByLabel('パスワード').fill('password')
  await agent.getByRole('button', { name: 'ログイン' }).click()
  const result = agent.getByRole('region', { name: '対応の満足度' })
  await openSection(agent, '対応の満足度')
  await expect(result.getByText('とても満足')).toBeVisible()
  await expect(result.getByText('すぐ直りました')).toBeVisible()
  await agentContext.close()
})
