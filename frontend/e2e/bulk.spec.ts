import type { Page } from '@playwright/test'
import { expect, statusMessage, test } from './fixtures'

async function submit(page: Page, summary: string) {
  await page.goto('portal/NET')
  await page.getByRole('link', { name: /通信の障害/ }).click()
  await page.getByLabel('件名').fill(summary)
  await page.getByLabel('影響の大きさ').selectOption('自分だけ')
  await page.getByRole('button', { name: '送信' }).click()
  await expect(page).toHaveURL(/\/requests\/NET-\d+$/)
  return page.url().split('/').at(-1) ?? ''
}

test('an agent changes several requests from the queue at once', async ({
  page,
  signIn,
  browser,
}) => {
  const stamp = String(Date.now())
  await signIn('customer', 'requests')
  const first = await submit(page, `一括で直す 1 ${stamp}`)
  const second = await submit(page, `一括で直す 2 ${stamp}`)

  const agentContext = await browser.newContext()
  const agent = await agentContext.newPage()
  await agent.goto('queue?view=open')
  await agent.getByLabel('メールアドレス').fill('network.lead@example.com')
  await agent.getByLabel('パスワード').fill('password')
  await agent.getByRole('button', { name: 'ログイン' }).click()
  const rows = agent.getByRole('row', { name: new RegExp(stamp) })
  await expect(rows).toHaveCount(2)

  await agent.getByRole('checkbox', { name: `${first} を選ぶ` }).check()
  await agent.getByRole('checkbox', { name: `${second} を選ぶ` }).check()
  const bar = agent.getByRole('region', { name: '一括操作' })
  await expect(bar.getByText('2 件を選択中')).toBeVisible()
  await bar.getByLabel('優先度を変える').selectOption('最高')
  await bar.getByRole('button', { name: '2 件に適用' }).click()
  await expect(statusMessage(agent)).toHaveText('2 件を変更しました。')
  await expect(rows.filter({ hasText: '最高' })).toHaveCount(2)
  await expect(bar).toBeHidden()

  await agent.getByRole('checkbox', { name: `${first} を選ぶ` }).check()
  await agent.getByRole('checkbox', { name: `${second} を選ぶ` }).check()
  await bar.getByLabel('ステータスを変える').selectOption('解決済み (2 件が移れる)')
  await bar.getByRole('button', { name: '2 件に適用' }).click()
  await expect(statusMessage(agent)).toHaveText('2 件を変更しました。')
  await expect(rows).toHaveCount(0)
  await agentContext.close()

  await page.goto(`requests/${second}`)
  await expect(page.getByText('「サポート待ち」から「解決済み」に変更しました')).toBeVisible()
})
