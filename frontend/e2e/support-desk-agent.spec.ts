import type { Page } from '@playwright/test'
import { expect, signOut, test } from './fixtures'

async function openUnassignedQueue(page: Page) {
  const loaded = page.waitForResponse(
    (response) => response.url().includes('/api/queue?') && response.ok(),
  )
  await page.goto('queue?view=unassigned')
  await loaded
}

test('an admin lets only the listed agents handle a support desk', async ({ page, signIn }) => {
  const key = `PAG${String(Date.now() % 1_000_000)}`
  const summary = `給与明細が届かない ${key}`
  await signIn('admin', 'admin/support-desks')
  await page.getByRole('button', { name: '新しいサポート窓口' }).click()
  await page.getByLabel('名前').fill(`人事 ${key}`)
  await page.getByLabel('キー').fill(key)
  await page.getByRole('button', { name: '作成' }).click()
  await page.getByRole('button', { name: /新しいリクエストタイプ/ }).click()
  await page.getByLabel('リクエストタイプ名').fill('給与の相談')
  await page.getByRole('button', { name: '保存' }).click()
  await expect(page.getByRole('button', { name: /給与の相談/ })).toBeVisible()

  await page.getByRole('link', { name: 'チーム' }).click()
  const agents = page.getByRole('form', { name: 'このサポート窓口を扱うエージェント' })
  await agents.getByLabel('決めたエージェントだけ').check()
  await agents.getByRole('button', { name: '保存' }).click()
  await expect(agents.getByRole('status')).toHaveText('保存しました')
  await signOut(page)

  await signIn('customer', `portal/${key}`)
  await page.getByRole('link', { name: /給与の相談/ }).click()
  await page.getByLabel('要約').fill(summary)
  await page.getByRole('button', { name: '送信' }).click()
  await expect(page.getByText(summary)).toBeVisible()
  await signOut(page)

  await signIn('agent')
  await openUnassignedQueue(page)
  await expect(page.getByRole('link', { name: summary })).toHaveCount(0)
  await signOut(page)

  await signIn('admin', `admin/support-desks/${key}?section=teams`)
  await agents.getByLabel('エージェント 花子').check()
  await agents.getByRole('button', { name: '保存' }).click()
  await expect(agents.getByRole('status')).toHaveText('保存しました')
  await signOut(page)

  await signIn('agent')
  await openUnassignedQueue(page)
  await expect(page.getByRole('link', { name: summary })).toBeVisible()
})
