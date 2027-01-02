import { expect, test } from './fixtures'

test('a customer and an agent talk a request through to resolution', async ({
  page,
  signIn,
  browser,
}) => {
  const summary = `VPN につながらない ${String(Date.now())}`
  await signIn('customer', 'portal/NET')
  await page.getByRole('link', { name: /通信の障害/ }).click()
  await page.getByLabel('件名').fill(summary)
  await page.getByLabel('影響の大きさ').selectOption('自分だけ')
  await page.getByRole('button', { name: '送信' }).click()
  await expect(page).toHaveURL(/\/requests\/NET-\d+$/)
  const key = page.url().split('/').at(-1) ?? ''

  const agentContext = await browser.newContext()
  const agent = await agentContext.newPage()
  await agent.goto(`queue/${key}`)
  await agent.getByLabel('メールアドレス').fill('network.lead@example.com')
  await agent.getByLabel('パスワード').fill('password')
  await agent.getByRole('button', { name: 'ログイン' }).click()
  await agent.getByRole('textbox', { name: '返信' }).fill('エラーメッセージを教えてください')
  await agent.getByRole('button', { name: '返信する' }).click()
  await expect(agent.getByText('エラーメッセージを教えてください')).toBeVisible()
  await agent.getByRole('button', { name: 'お客様の返信待ち' }).click()
  await expect(
    agent.getByText('「サポート待ち」から「お客様の返信待ち」に変更しました'),
  ).toBeVisible()

  await page.reload()
  await page.getByRole('textbox', { name: '返信' }).fill('「認証に失敗しました」と出ます')
  await page.getByRole('button', { name: '返信する' }).click()
  await expect(
    page.getByText('「お客様の返信待ち」から「サポート待ち」に変更しました'),
  ).toBeVisible()

  await agent.reload()
  await expect(agent.getByText('「認証に失敗しました」と出ます')).toBeVisible()
  await agent.getByRole('button', { name: '解決済み' }).click()
  await expect(agent.getByText('「サポート待ち」から「解決済み」に変更しました')).toBeVisible()

  await page.reload()
  await page.getByRole('button', { name: '再オープンする' }).click()
  await expect(page.getByText('「解決済み」から「サポート待ち」に変更しました')).toBeVisible()
  await page.getByRole('button', { name: '解決済みにする' }).click()
  await expect(page.getByRole('button', { name: '再オープンする' })).toBeVisible()

  await agent.reload()
  await agent.getByRole('button', { name: '完了' }).click()
  await expect(agent.getByText('「解決済み」から「完了」に変更しました')).toBeVisible()
  await agentContext.close()

  await page.reload()
  await expect(page.getByText('この依頼は完了しています')).toBeVisible()
  await expect(page.getByRole('textbox', { name: '返信' })).toHaveCount(0)
  await expect(page.getByRole('button', { name: '再オープンする' })).toHaveCount(0)
})

test('a customer keeps the reply they typed while the one before was being sent', async ({
  page,
  signIn,
}) => {
  await signIn('customer', 'portal/NET')
  await page.getByRole('link', { name: /通信の障害/ }).click()
  await page.getByLabel('件名').fill(`返信を続けて書く ${String(Date.now())}`)
  await page.getByLabel('影響の大きさ').selectOption('自分だけ')
  await page.getByRole('button', { name: '送信' }).click()
  await expect(page).toHaveURL(/\/requests\/NET-\d+$/)

  const held = Promise.withResolvers<undefined>()
  await page.route('**/api/requests/*/replies', async (route) => {
    await held.promise
    await route.continue()
  })
  const reply = page.getByRole('textbox', { name: '返信' })
  await reply.fill('先に送る返信')
  await page.getByRole('button', { name: '返信する' }).click()
  await expect(page.getByRole('button', { name: '送信中' })).toBeVisible()
  await reply.fill('続けて書いた返信')
  held.resolve(undefined)
  await expect(page.getByRole('button', { name: '返信する' })).toBeEnabled()
  await expect(page.getByText('先に送る返信')).toBeVisible()
  await expect(reply).toHaveValue('続けて書いた返信')
})
