import type { Page } from '@playwright/test'
import { expect, test, openSection } from './fixtures'

async function submit(page: Page, summary: string): Promise<string> {
  await page.goto('portal/NET')
  await page.getByRole('link', { name: /通信の障害/ }).click()
  await page.getByLabel('件名').fill(summary)
  await page.getByLabel('影響の大きさ').selectOption('自分だけ')
  await page.getByRole('button', { name: '送信' }).click()
  await expect(page).toHaveURL(/\/requests\/NET-\d+$/)
  return page.url().split('/').at(-1) ?? ''
}

test('an agent closes a duplicate and the customer is pointed to the original', async ({
  page,
  signIn,
  browser,
}) => {
  const stamp = String(Date.now())
  await signIn('customer', 'requests')
  const original = await submit(page, `共有フォルダが開けない ${stamp}`)
  const duplicate = await submit(page, `ファイルサーバーに入れない ${stamp}`)

  const agentContext = await browser.newContext()
  const agent = await agentContext.newPage()
  await agent.goto(`queue/${duplicate}`)
  await agent.getByLabel('メールアドレス').fill('network.lead@example.com')
  await agent.getByLabel('パスワード').fill('password')
  await agent.getByRole('button', { name: 'ログイン' }).click()
  const card = agent.getByRole('region', { name: '関連する依頼' })
  await openSection(agent, '関連する依頼')
  await expect(card.getByText('関連する依頼はありません。')).toBeVisible()
  await card.getByLabel('関係').selectOption('重複している (元の依頼を指定)')
  await card.getByLabel('依頼のキー').fill(original)
  await expect(card.getByLabel('この依頼を解決にして、お客様に元の依頼を案内する')).toBeChecked()
  await card.getByRole('button', { name: '関連付ける' }).click()
  await expect(card.getByRole('link', { name: new RegExp(original) })).toBeVisible()
  await expect(card.getByText('この依頼の元の依頼')).toBeVisible()

  await card.getByRole('link', { name: new RegExp(original) }).click()
  await expect(agent).toHaveURL(new RegExp(`/queue/${original}$`))
  await expect(
    agent.getByRole('region', { name: '関連する依頼' }).getByText('この依頼と重複している依頼'),
  ).toBeVisible()
  await agentContext.close()

  await page.goto(`requests/${duplicate}`)
  await expect(
    page.getByText(`この依頼は ${original}「共有フォルダが開けない ${stamp}」`),
  ).toBeVisible()
  await expect(page.getByText('「サポート待ち」から「解決済み」に変更しました')).toBeVisible()
})
