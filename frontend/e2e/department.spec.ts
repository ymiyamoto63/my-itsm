import type { Page } from '@playwright/test'
import { contractService, expect, signOut, test } from './fixtures'

async function openUnassignedQueue(page: Page) {
  const loaded = page.waitForResponse(
    (response) => response.url().includes('/api/queue?') && response.ok(),
  )
  await page.goto('queue?view=unassigned')
  await loaded
}

test('only members of the owning department handle a service', async ({ page, signIn }) => {
  const key = `PAG${String(Date.now() % 1_000_000)}`
  const department = `運用部 ${key}`
  const summary = `監視の通知が届かない ${key}`
  await signIn('admin', 'departments')
  await page.getByRole('button', { name: '主管部を追加' }).click()
  await page.getByLabel('主管部の名前').fill(department)
  await page.getByRole('button', { name: '保存' }).click()
  await expect(page.getByRole('heading', { name: department })).toBeVisible()

  await page.goto('services')
  await page.getByRole('button', { name: 'サービスを追加' }).click()
  await page.getByLabel('名前').fill(`運用 ${key}`)
  await page.getByLabel('キー').fill(key)
  await page.getByLabel('主管部').selectOption(department)
  await page.getByRole('button', { name: '作成' }).click()
  await page.getByRole('button', { name: /リクエストタイプを追加/ }).click()
  await page.getByLabel('リクエストタイプ名').fill('監視の相談')
  await page.getByRole('button', { name: '保存' }).click()
  await expect(page.getByRole('button', { name: /監視の相談/ })).toBeVisible()
  await contractService(page, `運用 ${key}`)
  await signOut(page)

  await signIn('customer', `portal/${key}`)
  await page.getByRole('link', { name: /監視の相談/ }).click()
  await page.getByLabel('件名').fill(summary)
  await page.getByRole('button', { name: '送信' }).click()
  await expect(page.getByText(summary)).toBeVisible()
  await signOut(page)

  await signIn('network.lead')
  await openUnassignedQueue(page)
  await expect(page.getByRole('link', { name: summary })).toHaveCount(0)
  await signOut(page)

  await signIn('admin', 'departments')
  await page.getByRole('button', { name: `${department} を編集` }).click()
  await page.getByLabel('ネットワーク 責任者').selectOption('社員')
  await page.getByRole('button', { name: '保存' }).click()
  await expect(page.getByRole('listitem').filter({ hasText: department })).toContainText(
    'ネットワーク 責任者',
  )
  await signOut(page)

  await signIn('network.lead')
  await openUnassignedQueue(page)
  await expect(page.getByRole('link', { name: summary })).toBeVisible()
})

test('the portal of a department opens in a new tab from its services', async ({
  page,
  signIn,
}) => {
  const key = `PRT${String(Date.now() % 1_000_000)}`
  const department = `ポータルの部 ${key}`
  const portal = `https://portal.example.com/${key}`
  await signIn('admin', 'departments')
  await page.getByRole('button', { name: '主管部を追加' }).click()
  await page.getByLabel('主管部の名前').fill(department)
  await page.getByLabel('ポータルの URL').fill('javascript:alert(1)')
  await expect(page.getByText('http:// か https:// で始まる URL を入れてください。')).toBeVisible()
  await page.getByLabel('ポータルの URL').fill(portal)
  await page.getByRole('button', { name: '保存' }).click()
  const link = page.getByRole('link', { name: `${department} のポータルを開く (新しいタブ)` })
  await expect(link).toHaveAttribute('href', portal)
  await expect(link).toHaveAttribute('target', '_blank')
  await expect(link).toHaveAttribute('rel', 'noopener noreferrer')

  await page.goto('services')
  await page.getByRole('button', { name: 'サービスを追加' }).click()
  await page.getByLabel('名前').fill(`ポータル ${key}`)
  await page.getByLabel('キー').fill(key)
  await page.getByLabel('主管部').selectOption(department)
  await page.getByRole('button', { name: '作成' }).click()
  await page.goto(`services/${key}`)
  await page
    .context()
    .route(portal, (route) =>
      route.fulfill({ contentType: 'text/html', body: '<title>部門のポータル</title>' }),
    )
  const opened = page.context().waitForEvent('page')
  await page.getByRole('link', { name: `${department} のポータルを開く (新しいタブ)` }).click()
  const tab = await opened
  await expect(tab).toHaveURL(portal)
  await tab.close()
  await contractService(page, `ポータル ${key}`)
  await signOut(page)

  await signIn('customer', `portal/${key}`)
  const customerLink = page.getByRole('link', {
    name: 'このサービスを提供する部門のポータルを開く (新しいタブ)',
  })
  await expect(customerLink).toHaveAttribute('href', portal)
  await expect(customerLink).toHaveAttribute('target', '_blank')
  await expect(page.getByText(department)).toHaveCount(0)
  await signOut(page)

  await signIn('admin', 'departments')

  await page.getByRole('button', { name: `${department} を編集` }).click()
  await page.getByLabel('ポータルの URL').fill('')
  await page.getByRole('button', { name: '保存' }).click()
  await expect(page.getByRole('listitem').filter({ hasText: department })).toBeVisible()
  await expect(
    page.getByRole('link', { name: `${department} のポータルを開く (新しいタブ)` }),
  ).toHaveCount(0)
})
