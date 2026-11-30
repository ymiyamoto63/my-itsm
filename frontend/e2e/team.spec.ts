import { expect, test } from './fixtures'

test('an admin forms a team, an agent hands a request to it and narrows the queue by it', async ({
  page,
  request,
  signIn,
}) => {
  const stamp = String(Date.now())
  const team = `窓口チーム ${stamp}`
  const summary = `チームの確認 ${stamp}`
  const raw = [
    `Message-ID: <${stamp}@team.e2e.example>`,
    'From: customer@example.com',
    'To: it@support.my-jsm.example',
    `Subject: =?UTF-8?B?${Buffer.from(summary).toString('base64')}?=`,
    'Content-Type: text/plain; charset=UTF-8',
    '',
    'チームに任せます',
  ].join('\r\n')
  const mailed = await request.post('/api/inbound-mail', {
    headers: { Authorization: 'Bearer dev-inbound-mail-token', 'Content-Type': 'message/rfc822' },
    data: raw,
  })
  expect(mailed.ok()).toBe(true)

  await signIn('admin', '/admin/projects/IT?section=teams')
  await page.getByRole('button', { name: 'チームを追加' }).click()
  await page.getByLabel('チームの名前').fill(team)
  await page.getByRole('checkbox', { name: 'エージェント 花子' }).check()
  await page.getByLabel('担当者の割り当て').selectOption({ label: 'メンバーに順番に割り当てる' })
  await page.getByRole('button', { name: '保存' }).click()
  await expect(page.getByRole('heading', { name: team })).toBeVisible()
  await expect(
    page.getByRole('listitem').filter({ hasText: team }).getByText('メンバーに順番に割り当てる'),
  ).toBeVisible()
  await page.getByRole('button', { name: 'ログアウト' }).click()

  await signIn('agent', '/queue?view=open')
  await page.getByRole('link', { name: summary }).click()
  await page.getByLabel('担当チーム').selectOption({ label: team })
  await expect(page.getByText(`担当チームを ${team} にしました`)).toBeVisible()
  await expect(page.getByLabel('担当者', { exact: true }).locator('option:checked')).toHaveText(
    'エージェント 花子',
  )

  await page.goto('/queue?view=open')
  const filters = page.getByRole('group', { name: '絞り込み' })
  await filters.getByRole('button', { name: /プロジェクト/ }).click()
  await page.getByRole('checkbox', { name: 'IT ヘルプデスク' }).check()
  await page.keyboard.press('Escape')
  await filters.getByRole('button', { name: /担当チーム/ }).click()
  await page.getByRole('checkbox', { name: team }).check()
  await page.keyboard.press('Escape')
  await expect(page.getByRole('link', { name: summary })).toBeVisible()
  await expect(page.getByRole('link', { name: /チームの確認/ })).toHaveCount(1)
})
