import { request } from '@playwright/test'
import { confirmIn, expect, statusMessage, test } from './fixtures'

test('an outside tool opens a request through a service webhook', async ({ page, signIn }) => {
  const stamp = String(Date.now())
  await signIn('admin', 'services/NET?section=webhooks')

  await page.getByLabel('Webhook の名前').fill(`監視 ${stamp}`)
  await page.getByLabel('作る依頼のリクエストタイプ').selectOption({ label: '通信の障害' })
  await page.getByRole('button', { name: 'Webhook を作る' }).click()
  await expect(statusMessage(page)).toContainText(`Webhook「監視 ${stamp}」を作りました。`)
  const url = await page.getByLabel('Webhook の URL').inputValue()
  expect(url).toMatch(/\/api\/webhooks\//)

  const tool = await request.newContext({ baseURL: new URL(page.url()).origin })
  const created = await tool.post(new URL(url).pathname, {
    data: { summary: `ディスク逼迫 ${stamp}`, details: 'db-01 の /var が 98%' },
  })
  expect(created.status()).toBe(201)
  const { request: key } = (await created.json()) as { request: string }
  await tool.dispose()

  await page.reload()
  const row = page.getByRole('listitem').filter({ hasText: `監視 ${stamp}` })
  await expect(row).toContainText('通信の障害')
  await expect(row).toContainText('最後に受け取った日時:')

  await page.goto(`queue/${key}`)
  await expect(page.getByRole('heading', { name: `ディスク逼迫 ${stamp}` })).toBeVisible()
  await expect(page.getByText('db-01 の /var が 98%')).toBeVisible()

  await page.goto('services/NET?section=webhooks')
  await page.getByRole('button', { name: `削除: 監視 ${stamp}` }).click()
  await confirmIn(page, '削除')
  await expect(page.getByText(`監視 ${stamp} を削除しました`)).toBeVisible()
  await expect(page.getByRole('listitem').filter({ hasText: `監視 ${stamp}` })).toHaveCount(0)
})
