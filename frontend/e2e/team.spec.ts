import type { Page } from '@playwright/test'
import { choose, expect, signOut, test } from './fixtures'
import { requirement } from './requirement'

async function openTeams(page: Page, department: string) {
  await page.goto('departments')
  await page
    .getByRole('listitem')
    .filter({ has: page.getByRole('heading', { name: department, exact: true }) })
    .getByRole('button', { name: 'チーム', exact: true })
    .click()
  return page.getByRole('region', { name: `${department} のチーム` })
}

test('an admin forms a team, an agent hands a request to it and narrows the queue by it', async ({
  page,
  request,
  signIn,
}) => {
  const stamp = String(Date.now())
  const team = `サービスチーム ${stamp}`
  const summary = `チームの確認 ${stamp}`
  const raw = [
    `Message-ID: <${stamp}@team.e2e.example>`,
    'From: customer@example.com',
    'To: net@support.my-itsm.example',
    `Subject: =?UTF-8?B?${Buffer.from(summary).toString('base64')}?=`,
    'Content-Type: text/plain; charset=UTF-8',
    '',
    'チームに任せます',
  ].join('\r\n')
  const mailed = await request.post('api/inbound-mail', {
    headers: { Authorization: 'Bearer dev-inbound-mail-token', 'Content-Type': 'message/rfc822' },
    data: raw,
  })
  expect(mailed.ok()).toBe(true)

  await signIn('admin')
  const teams = await openTeams(page, 'ネットワーク部')
  await teams.getByRole('button', { name: 'チームを追加' }).click()
  await teams.getByLabel('チームの名前').fill(team)
  await teams.getByRole('checkbox', { name: 'ネットワーク 責任者' }).check()
  await teams.getByLabel('担当者の割り当て').selectOption({ label: 'メンバーに順番に割り当てる' })
  await teams.getByRole('button', { name: '保存' }).click()
  await expect(teams.getByRole('heading', { name: team })).toBeVisible()
  await expect(
    teams.getByRole('listitem').filter({ hasText: team }).getByText('メンバーに順番に割り当てる'),
  ).toBeVisible()
  await signOut(page)

  await signIn('network.lead', 'queue?view=open')
  await page.getByRole('link', { name: summary }).click()
  await choose(page.getByLabel('担当チーム'), team)
  await expect(page.getByText(`担当チームを ${team} にしました`)).toBeVisible()
  await expect(page.getByLabel('担当者', { exact: true })).toContainText('ネットワーク 責任者')

  await page.goto('queue?view=open')
  const filters = page.getByRole('group', { name: '絞り込み' })
  await filters.getByRole('button', { name: /サービス/ }).click()
  await page.getByRole('checkbox', { name: 'ネットワーク' }).check()
  await page.keyboard.press('Escape')
  await filters.getByRole('button', { name: /担当チーム/ }).click()
  await page.getByRole('checkbox', { name: team }).check()
  await page.keyboard.press('Escape')
  await expect(page.getByRole('link', { name: summary })).toBeVisible()
  await expect(page.getByRole('link', { name: /チームの確認/ })).toHaveCount(1)
})

test(
  'an automation rule hands requests of one request type to a team',
  requirement('R65-1-1'),
  async ({ page, signIn }) => {
    const key = `TR${String(Date.now() % 1_000_000)}`
    const team = `回線 ${key}`
    await signIn('admin', 'services')
    await page.getByRole('button', { name: 'サービスを追加' }).click()
    await page.getByLabel('名前').fill(`振り分け ${key}`)
    await page.getByLabel('キー').fill(key)
    await page.getByLabel('主管部').selectOption('システム管理部')
    await page.getByRole('button', { name: '作成' }).click()
    await page.getByRole('button', { name: /リクエストタイプを追加/ }).click()
    await page.getByLabel('リクエストタイプ名').fill('回線の不調')
    await page.getByRole('button', { name: '保存' }).click()
    await expect(page.getByRole('button', { name: /回線の不調/ })).toBeVisible()

    const teams = await openTeams(page, 'システム管理部')
    await teams.getByRole('button', { name: 'チームを追加' }).click()
    await teams.getByLabel('チームの名前').fill(team)
    await teams.getByRole('checkbox', { name: 'システム管理 社員' }).check()
    await teams.getByLabel('担当者の割り当て').selectOption({ label: 'メンバーに順番に割り当てる' })
    await expect(teams.getByText('受け持つリクエストタイプ')).toHaveCount(0)
    await teams.getByRole('button', { name: '保存' }).click()
    await expect(teams.getByRole('heading', { name: team })).toBeVisible()

    await page.goto(`services/${key}?section=automation`)
    await page.getByRole('button', { name: 'ルールを追加' }).click()
    await page.getByLabel('ルール名').fill('回線はチームへ')
    await page.getByLabel('回線の不調').check()
    await page.getByLabel('1 番目の操作').selectOption('HAND_OVER')
    await page.getByLabel('チームに振り分ける').selectOption({ label: team })
    await page.getByRole('button', { name: '保存' }).click()
    await expect(page.getByRole('article', { name: '回線はチームへ' })).toContainText(
      `チーム「${team}」に振り分ける`,
    )
    await signOut(page)

    await signIn('customer', `portal/${key}`)
    await page.getByRole('link', { name: /回線の不調/ }).click()
    await page.getByLabel('件名').fill('社内の Wi-Fi がつながらない')
    await page.getByRole('button', { name: '送信' }).click()
    await expect(page.getByText('社内の Wi-Fi がつながらない')).toBeVisible()
    const requestKey = page.url().split('/').at(-1) ?? ''
    await signOut(page)

    await signIn('system.regular', `queue/${requestKey}`)
    await expect(page.getByLabel('担当チーム')).toHaveText(team)
    await expect(page.getByLabel('担当者', { exact: true })).toContainText('システム管理 社員')
  },
)
