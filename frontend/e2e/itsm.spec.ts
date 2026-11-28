import { expect, test } from './fixtures'

test('an agent ties incidents to the problem behind them', async ({ page, signIn, browser }) => {
  const stamp = String(Date.now())
  const incidentSummary = `メールが送れない ${stamp}`
  const problemSummary = `メールサーバーが止まる原因 ${stamp}`

  await signIn('customer', '/portal/IT')
  await expect(page.getByRole('link', { name: /PC・ソフトウェアのトラブル/ })).toBeVisible()
  await expect(page.getByRole('link', { name: /問題の調査/ })).toHaveCount(0)
  await page.getByRole('link', { name: /PC・ソフトウェアのトラブル/ }).click()
  await page.getByLabel('要約').fill(incidentSummary)
  await page.getByLabel('影響の大きさ').selectOption('チーム全体')
  await page.getByRole('button', { name: '送信' }).click()
  await expect(page).toHaveURL(/\/requests\/IT-\d+$/)
  await expect(page.getByText('インシデント', { exact: true })).toBeVisible()
  const incident = page.url().split('/').at(-1) ?? ''

  const agentContext = await browser.newContext()
  const agent = await agentContext.newPage()
  await agent.goto('/portal/IT')
  await agent.getByLabel('メールアドレス').fill('agent@example.com')
  await agent.getByLabel('パスワード').fill('password')
  await agent.getByRole('button', { name: 'ログイン' }).click()
  await agent.getByRole('link', { name: /問題の調査/ }).click()
  await agent.getByLabel('要約').fill(problemSummary)
  await agent.getByRole('button', { name: '送信' }).click()
  await expect(agent).toHaveURL(/\/requests\/IT-\d+$/)
  const problem = agent.url().split('/').at(-1) ?? ''

  await agent.goto(`/queue?view=custom&project=IT&workCategory=INCIDENT`)
  await agent.getByRole('link', { name: incidentSummary }).click()
  await agent.getByLabel('原因の問題').selectOption({ label: `${problem} ${problemSummary}` })
  await expect(agent.getByText(`問題 ${problem} に結び付けました`)).toBeVisible()

  await agent.getByRole('link', { name: `${problem} を開く` }).click()
  const incidents = agent.getByRole('region', { name: '結び付いたインシデント' })
  await expect(incidents.getByRole('link', { name: new RegExp(incidentSummary) })).toBeVisible()
  await expect(incidents.getByText(incident)).toBeVisible()
  await agentContext.close()
})
