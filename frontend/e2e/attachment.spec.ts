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
  await agent.locator('input[type=file]').setInputFiles([
    { name: '調査メモ.txt', mimeType: 'text/plain', buffer: Buffer.from('社内だけ') },
    {
      name: 'ダンプ.bin',
      mimeType: 'application/octet-stream',
      buffer: Buffer.alloc(10 * 1024 * 1024, 1),
    },
  ])
  await expect(
    agent.getByRole('list', { name: '添付するファイル' }).getByText('10 MB', { exact: true }),
  ).toBeVisible()
  await agent.getByRole('button', { name: 'メモを残す' }).click()
  await expect(agent.getByRole('link', { name: /調査メモ\.txt/ })).toBeVisible()
  const dump = agent.waitForEvent('download')
  await agent.getByRole('link', { name: /ダンプ\.bin/ }).click()
  expect((await dump).suggestedFilename()).toBe('ダンプ.bin')
  await agentContext.close()

  await page.reload()
  await expect(page.getByRole('link', { name: /エラー\.log/ })).toBeVisible()
  await expect(page.getByText('調査メモ.txt')).toHaveCount(0)
  await expect(page.getByText('ダンプ.bin')).toHaveCount(0)
})

const pixel =
  'iVBORw0KGgoAAAANSUhEUgAAAAEAAAABCAYAAAAfFcSJAAAADUlEQVR42mP8z8DwHwAFBQIAX8jx0gAAAABJRU5ErkJggg=='

test('a screenshot pasted into a reply is shown in place', async ({ page, signIn }) => {
  await signIn('customer', '/portal/IT')
  await page.getByRole('link', { name: /PC・ソフトウェアのトラブル/ }).click()
  await page.getByLabel('要約').fill(`エラーが出る ${String(Date.now())}`)
  await page.getByLabel('影響の大きさ').selectOption('自分だけ')
  await page.getByRole('button', { name: '送信' }).click()
  await expect(page).toHaveURL(/\/requests\/IT-\d+$/)

  const reply = page.getByRole('textbox', { name: '返信' })
  await reply.evaluate((textarea, png) => {
    const data = new DataTransfer()
    const bytes = Uint8Array.from(atob(png), (char) => char.charCodeAt(0))
    data.items.add(new File([bytes], 'image.png', { type: 'image/png' }))
    textarea.dispatchEvent(
      new ClipboardEvent('paste', { clipboardData: data, bubbles: true, cancelable: true }),
    )
  }, pixel)
  const drafts = page.getByRole('list', { name: '添付するファイル' })
  await expect(drafts.getByText('70 B')).toBeVisible()
  await page.getByRole('button', { name: '返信する' }).click()
  await expect(drafts).toHaveCount(0)

  const thumbnail = page.getByRole('button', { name: 'image.png を大きく表示' })
  await expect(thumbnail.getByRole('img')).toHaveJSProperty('naturalWidth', 1)
  await thumbnail.click()
  const viewer = page.getByRole('dialog', { name: 'image.png' })
  await expect(viewer.getByRole('img', { name: 'image.png' })).toBeVisible()
  await expect(viewer.getByRole('link', { name: 'ダウンロード' })).toBeVisible()
  await page.keyboard.press('Escape')
  await expect(viewer).toHaveCount(0)
})
