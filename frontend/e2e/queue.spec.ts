import { choose, expect, test } from './fixtures'

test('an agent works a request and the customer sees only the public reply', async ({
  page,
  signIn,
  browser,
}) => {
  const summary = `プリンターが動かない ${String(Date.now())}`
  await signIn('customer', 'portal/NET')
  await page.getByRole('link', { name: /通信の障害/ }).click()
  await page.getByLabel('件名').fill(summary)
  await page.getByLabel('影響の大きさ').selectOption('チーム全体')
  await page.getByRole('button', { name: '送信' }).click()
  await expect(page).toHaveURL(/\/requests\/NET-\d+$/)
  const key = page.url().split('/').at(-1) ?? ''

  const agentContext = await browser.newContext()
  const agent = await agentContext.newPage()
  await agent.goto('queue?view=unassigned')
  await agent.getByLabel('メールアドレス').fill('network.lead@example.com')
  await agent.getByLabel('パスワード').fill('password')
  await agent.getByRole('button', { name: 'ログイン' }).click()
  await agent.getByRole('link', { name: summary }).click()
  await expect(agent).toHaveURL(new RegExp(`/queue/${key}$`))

  const firstResponse = agent.getByRole('listitem').filter({ hasText: '初回応答' })
  const resolution = agent.getByRole('listitem').filter({ hasText: '解決' })
  await expect(firstResponse.getByText('目標 4時間')).toBeVisible()
  await expect(firstResponse.locator('[data-test="sla-badge"]')).toContainText('残り')

  await agent.getByRole('button', { name: '自分に割り当てる' }).click()
  await expect(agent.getByLabel('担当者', { exact: true })).not.toHaveText('未割り当て')
  await choose(agent.getByLabel('優先度', { exact: true }), '高')
  await expect(agent.getByText('優先度を「中」から「高」に変更しました')).toBeVisible()
  await agent.getByRole('button', { name: '対応中' }).click()
  await expect(
    agent.getByText('ステータスを「サポート待ち」から「対応中」に変更しました'),
  ).toBeVisible()

  await agent.getByRole('radio', { name: '社内メモ' }).click()
  await agent.getByRole('textbox', { name: '社内メモ' }).fill('トナー切れの可能性')
  await agent.getByRole('button', { name: 'メモを残す' }).click()
  await expect(agent.getByText('トナー切れの可能性')).toBeVisible()
  await agent.getByRole('radio', { name: '返信' }).click()
  await agent.getByRole('textbox', { name: '返信' }).fill('トナーを交換してお試しください')
  await agent.getByRole('button', { name: '返信する' }).click()
  await expect(agent.getByText('トナーを交換してお試しください')).toBeVisible()
  await agent.getByRole('button', { name: 'お客様の返信待ち' }).click()
  await expect(firstResponse.locator('[data-test="sla-badge"]')).toHaveText('達成')
  await expect(resolution.locator('[data-test="sla-badge"]')).toContainText('停止中')

  await agent.getByRole('link', { name: 'キュー', exact: true }).click()
  await expect(agent.getByRole('link', { name: summary })).toBeVisible()
  await expect(
    agent.getByRole('row').filter({ hasText: summary }).locator('[data-test="sla-badge"]'),
  ).toContainText('停止中')
  await agentContext.close()

  await page.reload()
  await expect(page.getByText('お客様の返信待ち').first()).toBeVisible()
  await expect(page.getByText('トナーを交換してお試しください')).toBeVisible()
  await expect(page.getByText('トナー切れの可能性')).toHaveCount(0)
  await expect(page.getByText('優先度を')).toHaveCount(0)
})
