import type { Page } from '@playwright/test'
import { contractService, expect, signOut, test } from './fixtures'

async function openUnassignedQueue(page: Page) {
  const loaded = page.waitForResponse(
    (response) => response.url().includes('/api/queue?') && response.ok(),
  )
  await page.goto('queue?view=unassigned')
  await loaded
}

test('only members of the owning department handle a support desk', async ({ page, signIn }) => {
  const key = `PAG${String(Date.now() % 1_000_000)}`
  const department = `運用部 ${key}`
  const summary = `監視の通知が届かない ${key}`
  await signIn('admin', 'departments')
  await page.getByRole('button', { name: '主管部を追加' }).click()
  await page.getByLabel('主管部の名前').fill(department)
  await page.getByRole('button', { name: '保存' }).click()
  await expect(page.getByRole('heading', { name: department })).toBeVisible()

  await page.goto('admin/support-desks')
  await page.getByRole('button', { name: '新しいサポート窓口' }).click()
  await page.getByLabel('名前').fill(`運用 ${key}`)
  await page.getByLabel('キー').fill(key)
  await page.getByLabel('主管部').selectOption(department)
  await page.getByRole('button', { name: '作成' }).click()
  await page.getByRole('button', { name: /新しいリクエストタイプ/ }).click()
  await page.getByLabel('リクエストタイプ名').fill('監視の相談')
  await page.getByRole('button', { name: '保存' }).click()
  await expect(page.getByRole('button', { name: /監視の相談/ })).toBeVisible()
  await contractService(page, `運用 ${key}`)
  await signOut(page)

  await signIn('customer', `portal/${key}`)
  await page.getByRole('link', { name: /監視の相談/ }).click()
  await page.getByLabel('要約').fill(summary)
  await page.getByRole('button', { name: '送信' }).click()
  await expect(page.getByText(summary)).toBeVisible()
  await signOut(page)

  await signIn('agent')
  await openUnassignedQueue(page)
  await expect(page.getByRole('link', { name: summary })).toHaveCount(0)
  await signOut(page)

  await signIn('admin', 'departments')
  await page.getByRole('button', { name: `${department} を編集` }).click()
  await page.getByLabel('エージェント 花子').selectOption('社員')
  await page.getByRole('button', { name: '保存' }).click()
  await expect(page.getByRole('listitem').filter({ hasText: department })).toContainText(
    'エージェント 花子',
  )
  await signOut(page)

  await signIn('agent')
  await openUnassignedQueue(page)
  await expect(page.getByRole('link', { name: summary })).toBeVisible()
})
