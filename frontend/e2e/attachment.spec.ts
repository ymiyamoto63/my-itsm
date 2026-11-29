import { expect, test } from './fixtures'

test('a customer sends a file with a reply and the agent keeps an internal one', async ({
  page,
  signIn,
  browser,
}) => {
  const summary = `画面が真っ白になる ${String(Date.now())}`
  await signIn('customer', '/portal/IT')
  await page.getByRole('link', { name: /PC・ソフトウェアのトラブル/ }).click()
  await page.getByLabel('要約').fill(summary)
  await page.getByLabel('影響の大きさ').selectOption('自分だけ')
  await page.locator('input[type=file]').setInputFiles({
    name: '画面.txt',
    mimeType: 'text/plain',
    buffer: Buffer.from('真っ白'),
  })
  await expect(page.getByRole('list', { name: '添付するファイル' }).getByText('9 B')).toBeVisible()
  await page.getByRole('button', { name: '送信' }).click()
  await expect(page).toHaveURL(/\/requests\/IT-\d+$/)
  const key = page.url().split('/').at(-1) ?? ''
  await expect(page.getByRole('link', { name: /画面\.txt/ })).toBeVisible()

  await page.locator('input[type=file]').setInputFiles({
    name: 'エラー.log',
    mimeType: 'text/plain',
    buffer: Buffer.from('NullPointerException at line 42'),
  })
  const drafts = page.getByRole('list', { name: '添付するファイル' })
  await expect(drafts.getByText('31 B')).toBeVisible()
  await page.getByRole('button', { name: '返信する' }).click()
  await expect(drafts).toHaveCount(0)

  const sent = page.getByRole('link', { name: /エラー\.log/ })
  await expect(sent).toBeVisible()
  const download = page.waitForEvent('download')
  await sent.click()
  expect((await download).suggestedFilename()).toBe('エラー.log')

  const agentContext = await browser.newContext()
  const agent = await agentContext.newPage()
  await agent.goto(`/queue/${key}`)
  await agent.getByLabel('メールアドレス').fill('agent@example.com')
  await agent.getByLabel('パスワード').fill('password')
  await agent.getByRole('button', { name: 'ログイン' }).click()
  await expect(agent.getByRole('link', { name: /エラー\.log/ })).toBeVisible()
  await expect(agent.getByRole('link', { name: /画面\.txt/ })).toBeVisible()
  await agent.getByRole('radio', { name: '社内メモ' }).click()
  await agent.locator('input[type=file]').setInputFiles({
    name: '調査メモ.txt',
    mimeType: 'text/plain',
    buffer: Buffer.from('社内だけ'),
  })
  await expect(agent.getByRole('button', { name: 'メモを残す' })).toBeEnabled()
  await agent.getByRole('button', { name: 'メモを残す' }).click()
  await expect(agent.getByRole('link', { name: /調査メモ\.txt/ })).toBeVisible()
  await agentContext.close()

  await page.reload()
  await expect(page.getByRole('link', { name: /エラー\.log/ })).toBeVisible()
  await expect(page.getByText('調査メモ.txt')).toHaveCount(0)
})
