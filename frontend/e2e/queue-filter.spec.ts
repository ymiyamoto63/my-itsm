import { expect, test } from './fixtures'

test('an agent narrows the queue and keeps the conditions as a shared view', async ({
  page,
  request,
  signIn,
}) => {
  const summary = `絞り込みの確認 ${String(Date.now())}`
  const raw = [
    `Message-ID: <${String(Date.now())}@filter.e2e.example>`,
    'From: customer@example.com',
    'To: it@support.my-jsm.example',
    `Subject: =?UTF-8?B?${Buffer.from(summary).toString('base64')}?=`,
    'Content-Type: text/plain; charset=UTF-8',
    '',
    'プリンター',
  ].join('\r\n')
  const mailed = await request.post('/api/inbound-mail', {
    headers: { Authorization: 'Bearer dev-inbound-mail-token', 'Content-Type': 'message/rfc822' },
    data: raw,
  })
  expect(mailed.ok()).toBe(true)
  const viewName = `IT の最高優先度 ${String(Date.now())}`

  await signIn('agent', '/queue?view=open')
  const row = page.getByRole('link', { name: summary })
  await expect(row).toBeVisible()

  const filters = page.getByRole('group', { name: '絞り込み' })
  await filters.getByRole('button', { name: /プロジェクト/ }).click()
  await page.getByRole('checkbox', { name: 'IT ヘルプデスク' }).check()
  await page.keyboard.press('Escape')
  await expect(filters.getByRole('button', { name: /プロジェクト: IT ヘルプデスク/ })).toBeVisible()
  await expect(row).toBeVisible()

  await filters.getByRole('button', { name: /優先度/ }).click()
  await page.getByRole('checkbox', { name: '最高' }).check()
  await page.keyboard.press('Escape')
  await expect(row).toHaveCount(0)

  await page.getByRole('button', { name: 'ビューとして保存' }).click()
  await page.getByLabel('ビューの名前').fill(viewName)
  await page.getByLabel('チームに共有する').check()
  await page.getByRole('button', { name: '保存', exact: true }).click()
  const saved = page.locator('[data-test="saved-filter"]', { hasText: viewName })
  await expect(saved).toHaveAttribute('aria-current', 'page')

  await page.reload()
  await expect(filters.getByRole('button', { name: /優先度: 最高/ })).toBeVisible()
  await expect(row).toHaveCount(0)

  await filters.getByRole('button', { name: /優先度/ }).click()
  await page.getByRole('checkbox', { name: '最高' }).uncheck()
  await page.keyboard.press('Escape')
  await expect(row).toBeVisible()
  await page.getByRole('button', { name: `「${viewName}」を上書き保存` }).click()
  await expect(page.getByRole('button', { name: 'このビューを削除' })).toBeVisible()

  await page.getByRole('button', { name: 'このビューを削除' }).click()
  await expect(saved).toHaveCount(0)
  await expect(page.getByRole('link', { name: '自分の担当' })).toHaveAttribute(
    'aria-current',
    'page',
  )
})
