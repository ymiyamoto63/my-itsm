import { request } from '@playwright/test'
import { confirmIn, expect, signOut, statusMessage, test } from './fixtures'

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
  await page.getByRole('combobox', { name: /^サービス/ }).selectOption('NET')
  const integrations = page.getByRole('region', { name: '受け口' })
  await integrations.getByLabel('名前').fill(`Prometheus ${stamp}`)
  await integrations.getByRole('button', { name: '受け口を作る' }).click()
  await expect(statusMessage(integrations)).toContainText(`「Prometheus ${stamp}」を作りました。`)
  const url = await integrations.getByLabel('送り先の URL').inputValue()
  expect(url).toMatch(/\/api\/alert-intake\//)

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
  await page.getByRole('combobox', { name: /^サービス/ }).selectOption('NET')
  await expect(row).toContainText('2 回')
  await expect(row).toContainText('最高')
  await row.getByRole('link').click()

  await expect(page.getByRole('heading', { name: `DB の接続数が上限 ${stamp}` })).toBeVisible()
  await expect(page.getByText('db-01: 500/500')).toBeVisible()
  await page.getByRole('button', { name: '確認する' }).click()
  await expect(page.getByText('管理者 太郎 さんが')).toBeVisible()
  await expect(page.getByRole('button', { name: '確認する' })).toHaveCount(0)

  await page.getByLabel('作る依頼のリクエストタイプ').selectOption({ label: '通信の障害' })
  await page.getByRole('button', { name: 'インシデントの依頼を作る' }).click()
  const requestLink = page.getByRole('link', { name: /^NET-\d+$/ })
  await expect(requestLink).toBeVisible()
  await page.getByRole('button', { name: '解決済みにする' }).click()
  await expect(page.getByText('解決済み', { exact: true })).toBeVisible()

  const resolved = await tool.post(new URL(url).pathname, {
    data: { ...alert, resolved: true },
  })
  expect(((await resolved.json()) as { outcome: string }).outcome).toBe('IGNORED')
  await tool.dispose()

  await requestLink.click()
  await expect(page.getByRole('heading', { name: `DB の接続数が上限 ${stamp}` })).toBeVisible()

  await page.goto('alerts')
  await page.getByRole('combobox', { name: /^サービス/ }).selectOption('NET')
  await integrations.getByRole('button', { name: `削除: Prometheus ${stamp}` }).click()
  await confirmIn(page, '削除')
  await expect(
    integrations.getByRole('listitem').filter({ hasText: `Prometheus ${stamp}` }),
  ).toHaveCount(0)
})

test('agents see alerts and only the lead of the department manages the integrations', async ({
  page,
  signIn,
}) => {
  await signIn('network.lead', 'alerts')
  await page.getByRole('combobox', { name: /^サービス/ }).selectOption('NET')
  await page.getByRole('button', { name: '確認済み' }).click()
  await expect(
    page.getByRole('list', { name: '確認済み' }).getByText('コアスイッチの CPU 使用率が高い'),
  ).toBeVisible()
  await expect(page.getByRole('region', { name: '受け口' })).toBeVisible()
  await signOut(page)

  await signIn('network.regular', 'alerts')
  await page.getByRole('combobox', { name: /^サービス/ }).selectOption('NET')
  await page.getByRole('button', { name: '確認済み' }).click()
  await expect(
    page.getByRole('list', { name: '確認済み' }).getByText('コアスイッチの CPU 使用率が高い'),
  ).toBeVisible()
  await expect(page.getByRole('region', { name: '受け口' })).toHaveCount(0)
})
