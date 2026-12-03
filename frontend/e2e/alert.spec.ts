import { request } from '@playwright/test'
import { expect, test } from './fixtures'

test('an admin connects a monitoring tool and staff handle its alerts', async ({
  page,
  signIn,
}) => {
  const stamp = String(Date.now())
  await signIn('admin', '')
  await page
    .getByRole('navigation', { name: 'メインメニュー' })
    .getByRole('link', { name: 'アラート' })
    .click()
  await page.getByLabel('プロジェクト').selectOption({ label: 'IT ヘルプデスク' })
  const integrations = page.getByRole('region', { name: '受け口' })
  await integrations.getByLabel('名前').fill(`Prometheus ${stamp}`)
  await integrations.getByRole('button', { name: '受け口を作る' }).click()
  await expect(integrations.getByRole('status')).toContainText(
    `「Prometheus ${stamp}」を作りました。`,
  )
  const url = await integrations.getByLabel('送り先の URL').inputValue()
  expect(url).toMatch(/\/api\/alert-intake\//)
  await expect(
    integrations.getByRole('listitem').filter({ hasText: `Prometheus ${stamp}` }),
  ).toContainText('サービスアカウント: 既定')

  const tool = await request.newContext({ baseURL: new URL(page.url()).origin })
  const alert = {
    summary: `DB の接続数が上限 ${stamp}`,
    details: 'db-01: 500/500',
    key: `db-${stamp}`,
    priority: 'P1',
  }
  expect((await tool.post(new URL(url).pathname, { data: alert })).status()).toBe(201)
  expect((await tool.post(new URL(url).pathname, { data: alert })).status()).toBe(200)

  const open = page.getByRole('list', { name: '未対応' })
  const row = open.getByRole('listitem').filter({ hasText: `DB の接続数が上限 ${stamp}` })
  await page.reload()
  await page.getByLabel('プロジェクト').selectOption({ label: 'IT ヘルプデスク' })
  await expect(row).toContainText('2 回')
  await expect(row).toContainText('最高')
  await row.getByRole('link').click()

  await expect(page.getByRole('heading', { name: `DB の接続数が上限 ${stamp}` })).toBeVisible()
  await expect(page.getByText('db-01: 500/500')).toBeVisible()
  await page.getByRole('button', { name: '確認する' }).click()
  await expect(page.getByText('管理者 太郎 さんが')).toBeVisible()
  await expect(page.getByRole('button', { name: '確認する' })).toHaveCount(0)

  await page
    .getByLabel('作る依頼のリクエストタイプ')
    .selectOption({ label: 'PC・ソフトウェアのトラブル' })
  await page.getByRole('button', { name: 'インシデントの依頼を作る' }).click()
  const requestLink = page.getByRole('link', { name: /^IT-\d+$/ })
  await expect(requestLink).toBeVisible()
  await page.getByRole('button', { name: 'クローズする' }).click()
  await expect(page.getByText('クローズ', { exact: true })).toBeVisible()

  const resolved = await tool.post(new URL(url).pathname, {
    data: { ...alert, resolved: true },
  })
  expect(((await resolved.json()) as { outcome: string }).outcome).toBe('IGNORED')
  await tool.dispose()

  await requestLink.click()
  await expect(page.getByRole('heading', { name: `DB の接続数が上限 ${stamp}` })).toBeVisible()

  await page.goto('alerts')
  await page.getByLabel('プロジェクト').selectOption({ label: 'IT ヘルプデスク' })
  page.once('dialog', (dialog) => dialog.accept())
  await integrations.getByRole('button', { name: `削除: Prometheus ${stamp}` }).click()
  await expect(
    integrations.getByRole('listitem').filter({ hasText: `Prometheus ${stamp}` }),
  ).toHaveCount(0)
})

test('alerts go to the service account chosen for their integration', async ({ page, signIn }) => {
  const stamp = String(Date.now())
  await signIn('admin', 'alerts')
  await page.getByLabel('プロジェクト').selectOption({ label: 'IT ヘルプデスク' })
  const integrations = page.getByRole('region', { name: '受け口' })
  await integrations.getByLabel('サービスアカウント', { exact: true }).selectOption('大阪')
  await integrations.getByLabel('名前').fill(`大阪の監視 ${stamp}`)
  await integrations.getByRole('button', { name: '受け口を作る' }).click()
  const url = await integrations.getByLabel('送り先の URL').inputValue()
  await expect(
    integrations.getByRole('listitem').filter({ hasText: `大阪の監視 ${stamp}` }),
  ).toContainText('サービスアカウント: 大阪')

  const tool = await request.newContext({ baseURL: new URL(page.url()).origin })
  const summary = `大阪のプリンターが止まった ${stamp}`
  expect((await tool.post(new URL(url).pathname, { data: { summary } })).status()).toBe(201)
  await tool.dispose()

  const switcher = page.getByRole('combobox', { name: '表示するサービスアカウント' })
  const alert = page.getByRole('list', { name: '未対応' }).getByText(summary)
  await switcher.selectOption('既定')
  await page.getByLabel('プロジェクト').selectOption({ label: 'IT ヘルプデスク' })
  await expect(page.getByRole('list', { name: '未対応' })).toBeVisible()
  await expect(alert).toHaveCount(0)
  await switcher.selectOption('大阪')
  await page.getByLabel('プロジェクト').selectOption({ label: 'IT ヘルプデスク' })
  await expect(alert).toBeVisible()
  await switcher.selectOption('所属するすべて')

  page.once('dialog', (dialog) => dialog.accept())
  await integrations.getByRole('button', { name: `削除: 大阪の監視 ${stamp}` }).click()
  await expect(
    integrations.getByRole('listitem').filter({ hasText: `大阪の監視 ${stamp}` }),
  ).toHaveCount(0)
})

test('agents see alerts but cannot manage the integrations', async ({ page, signIn }) => {
  await signIn('agent', 'alerts')
  await page.getByLabel('プロジェクト').selectOption({ label: 'IT ヘルプデスク' })
  await page.getByRole('button', { name: '確認済み' }).click()
  await expect(
    page.getByRole('list', { name: '確認済み' }).getByText('ファイルサーバーの空きが 10% 未満'),
  ).toBeVisible()
  await expect(page.getByRole('region', { name: '受け口' })).toHaveCount(0)
})
