import { expect, test } from './fixtures'

test('an agent works a request and the customer sees only the public reply', async ({
  page,
  signIn,
  browser,
}) => {
  const summary = `プリンターが動かない ${String(Date.now())}`
  await signIn('customer', '/portal/IT')
  await page.getByRole('link', { name: /PC・ソフトウェアのトラブル/ }).click()
  await page.getByLabel('要約').fill(summary)
  await page.getByLabel('影響の大きさ').selectOption('チーム全体')
  await page.getByRole('button', { name: '送信' }).click()
  await expect(page).toHaveURL(/\/requests\/IT-\d+$/)
  const key = page.url().split('/').at(-1) ?? ''

  const agentContext = await browser.newContext()
  const agent = await agentContext.newPage()
  await agent.goto('/queue?view=unassigned')
  await agent.getByLabel('メールアドレス').fill('agent@example.com')
  await agent.getByLabel('パスワード').fill('password')
  await agent.getByRole('button', { name: 'ログイン' }).click()
  await agent.getByRole('link', { name: summary }).click()
  await expect(agent).toHaveURL(new RegExp(`/queue/${key}$`))

  await agent.getByRole('button', { name: '自分に割り当てる' }).click()
  await expect(agent.getByLabel('担当者')).toHaveValue(/.+/)
  await agent.getByLabel('優先度').selectOption('HIGH')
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

  await agent.getByRole('link', { name: 'キュー', exact: true }).click()
  await expect(agent.getByRole('link', { name: summary })).toBeVisible()
  await agentContext.close()

  await page.reload()
  await expect(page.getByText('お客様の返信待ち').first()).toBeVisible()
  await expect(page.getByText('トナーを交換してお試しください')).toBeVisible()
  await expect(page.getByText('トナー切れの可能性')).toHaveCount(0)
  await expect(page.getByText('優先度を')).toHaveCount(0)
})
