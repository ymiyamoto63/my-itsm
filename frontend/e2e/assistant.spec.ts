import { expect, signOut, statusMessage, test } from './fixtures'

test('the assistant panel answers that no AI is connected and forgets the talk at sign-out', async ({
  page,
  signIn,
}) => {
  const summary = `メールが送れない ${String(Date.now())}`
  await signIn('customer', 'portal/NET')
  await page.getByRole('link', { name: /通信の障害/ }).click()
  await page.getByLabel('件名').fill(summary)
  await page.getByLabel('影響の大きさ').selectOption('自分だけ')
  await page.getByRole('button', { name: '送信' }).click()
  await expect(page).toHaveURL(/\/requests\/NET-\d+$/)
  const key = page.url().split('/').at(-1) ?? ''

  await page.getByRole('button', { name: 'AI アシスタントを開く' }).click()
  const panel = page.getByRole('complementary', { name: 'AI アシスタント' })
  await expect(panel.getByRole('note')).toContainText('AI はまだ接続されていません')
  const removeContext = panel.getByRole('button', { name: `依頼 ${key} を会話の文脈から外す` })
  await expect(removeContext).toBeVisible()
  await panel.getByRole('button', { name: 'VPN につながらない' }).click()
  const log = panel.getByRole('log', { name: '会話' })
  await expect(log).toContainText(`この画面: 依頼 ${key}`)
  await expect(log).toContainText('まだ AI に接続されていないため、お答えできません。')

  await page.getByRole('link', { name: '依頼の状況' }).first().click()
  await expect(log).toContainText('VPN につながらない')
  await expect(removeContext).toHaveCount(0)
  await panel.getByLabel('AI アシスタントへのメッセージ').fill('依頼の状況は?')
  await panel.getByLabel('AI アシスタントへのメッセージ').press('Enter')
  await expect(log).toContainText('依頼の状況は?')

  await page.keyboard.press('Control+j')
  await expect(panel).toHaveCount(0)
  await page.keyboard.press('Control+j')
  await expect(log).toContainText('依頼の状況は?')
  await signOut(page)

  await signIn('network.lead', '')
  await expect(panel.getByRole('log')).toHaveCount(0)
  await expect(panel.getByRole('button', { name: 'この依頼を要約して' })).toBeVisible()
  await panel.getByRole('button', { name: 'AI アシスタントを閉じる' }).click()
  await expect(panel).toHaveCount(0)
})

test('an admin can turn the assistant off for everyone and back on', async ({ page, signIn }) => {
  await signIn('admin', 'admin/users')
  const setting = page.getByLabel('AI アシスタントを使えるようにする')
  const button = page.getByRole('button', { name: 'AI アシスタントを開く' })
  await expect(setting).toBeChecked()
  await expect(button).toBeVisible()

  await setting.uncheck()
  await expect(button).toHaveCount(0)
  await signOut(page)
  await signIn('customer', 'portal/NET')
  await expect(page.getByRole('link', { name: /通信の障害/ })).toBeVisible()
  await expect(button).toHaveCount(0)
  await signOut(page)

  await signIn('admin', 'admin/users')
  await page.getByLabel('AI アシスタントを使えるようにする').check()
  await expect(button).toBeVisible()
})

test('a reply the assistant proposes is sent only when the customer confirms it', async ({
  page,
  signIn,
}) => {
  const summary = `プリンターが動かない ${String(Date.now())}`
  await signIn('customer', 'portal/NET')
  await page.getByRole('link', { name: /通信の障害/ }).click()
  await page.getByLabel('件名').fill(summary)
  await page.getByLabel('影響の大きさ').selectOption('自分だけ')
  await page.getByRole('button', { name: '送信' }).click()
  await expect(page).toHaveURL(/\/requests\/NET-\d+$/)
  const key = page.url().split('/').at(-1) ?? ''
  const proposal = {
    kind: 'REPLY',
    key,
    summary,
    body: '再起動したら直りました',
    internal: false,
    asStaff: false,
  }
  await page.route('**/api/assistant/replies', (route) =>
    route.fulfill({
      contentType: 'text/event-stream',
      body: [
        'event:text\ndata:{"text":"返信の案を作りました。"}\n\n',
        `event:proposals\ndata:${JSON.stringify([proposal])}\n\n`,
        'event:citations\ndata:[]\n\n',
        'event:done\ndata:\n\n',
      ].join(''),
    }),
  )

  await page.getByRole('button', { name: 'AI アシスタントを開く' }).click()
  const panel = page.getByRole('complementary', { name: 'AI アシスタント' })
  await panel.getByLabel('AI アシスタントへのメッセージ').fill('直ったと返信して')
  await panel.getByLabel('AI アシスタントへのメッセージ').press('Enter')
  const card = panel.getByRole('region', { name: '返信の案' })
  await expect(card).toContainText('まだ送っていません')
  await expect(page.getByText('再起動したら直りました')).toHaveCount(0)

  await card.getByLabel('本文').fill('再起動したら直りました。ありがとうございました')
  await card.getByRole('button', { name: 'この内容で送る' }).click()
  await expect(statusMessage(card)).toContainText('送りました。')
  await expect(
    page.getByRole('main').getByText('再起動したら直りました。ありがとうございました'),
  ).toBeVisible()
})
