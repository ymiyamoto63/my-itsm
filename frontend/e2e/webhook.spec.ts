import { request } from '@playwright/test'
import { expect, test } from './fixtures'

test('an outside tool opens a request through a project webhook', async ({ page, signIn }) => {
  const stamp = String(Date.now())
  await signIn('admin', '/admin/projects/IT?section=webhooks')

  await page.getByLabel('Webhook の名前').fill(`監視 ${stamp}`)
  await page
    .getByLabel('作る依頼のリクエストタイプ')
    .selectOption({ label: 'PC・ソフトウェアのトラブル' })
  await page.getByRole('button', { name: 'Webhook を作る' }).click()
  await expect(page.getByRole('status')).toContainText(`Webhook「監視 ${stamp}」を作りました。`)
  const url = await page.getByLabel('Webhook の URL').inputValue()
  expect(url).toMatch(/\/api\/webhooks\//)

  const tool = await request.newContext({ baseURL: new URL(page.url()).origin })
  const alert = { summary: `ディスク逼迫 ${stamp}`, details: 'db-01 の /var', key: `disk-${stamp}` }
  const created = await tool.post(new URL(url).pathname, { data: alert })
  expect(created.status()).toBe(201)
  const { request: key } = (await created.json()) as { request: string }
  const again = await tool.post(new URL(url).pathname, { data: { ...alert, details: 'まだ 98%' } })
  expect(again.status()).toBe(200)
  await tool.dispose()

  await page.reload()
  const row = page.getByRole('listitem').filter({ hasText: `監視 ${stamp}` })
  await expect(row).toContainText('PC・ソフトウェアのトラブル')
  await expect(row).toContainText('最後に受け取った日時:')

  await page.goto(`/queue/${key}`)
  await expect(page.getByRole('heading', { name: `ディスク逼迫 ${stamp}` })).toBeVisible()
  await expect(page.getByText('まだ 98%')).toBeVisible()

  await page.goto('/admin/projects/IT?section=webhooks')
  page.once('dialog', (dialog) => dialog.accept())
  await page.getByRole('button', { name: `削除: 監視 ${stamp}` }).click()
  await expect(page.getByRole('listitem').filter({ hasText: `監視 ${stamp}` })).toHaveCount(0)
})
