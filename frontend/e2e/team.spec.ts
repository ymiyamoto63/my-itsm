import { expect, signOut, test } from './fixtures'

test('an admin forms a team, an agent hands a request to it and narrows the queue by it', async ({
  page,
  request,
  signIn,
}) => {
  const stamp = String(Date.now())
  const team = `サポート窓口チーム ${stamp}`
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

  await signIn('admin', 'admin/support-desks/NET?section=teams')
  await page.getByRole('button', { name: 'チームを追加' }).click()
  await page.getByLabel('チームの名前').fill(team)
  await page.getByRole('checkbox', { name: 'エージェント 花子' }).check()
  await page.getByLabel('担当者の割り当て').selectOption({ label: 'メンバーに順番に割り当てる' })
  await page
    .locator('form')
    .filter({ has: page.getByLabel('チームの名前') })
    .getByRole('button', { name: '保存' })
    .click()
  await expect(page.getByRole('heading', { name: team })).toBeVisible()
  await expect(
    page.getByRole('listitem').filter({ hasText: team }).getByText('メンバーに順番に割り当てる'),
  ).toBeVisible()
  await signOut(page)

  await signIn('agent', 'queue?view=open')
  await page.getByRole('link', { name: summary }).click()
  await page.getByLabel('担当チーム').selectOption({ label: team })
  await expect(page.getByText(`担当チームを ${team} にしました`)).toBeVisible()
  await expect(page.getByLabel('担当者', { exact: true }).locator('option:checked')).toHaveText(
    'エージェント 花子',
  )

  await page.goto('queue?view=open')
  const filters = page.getByRole('group', { name: '絞り込み' })
  await filters.getByRole('button', { name: /サポート窓口/ }).click()
  await page.getByRole('checkbox', { name: 'ネットワーク サポート窓口' }).check()
  await page.keyboard.press('Escape')
  await filters.getByRole('button', { name: /担当チーム/ }).click()
  await page.getByRole('checkbox', { name: team }).check()
  await page.keyboard.press('Escape')
  await expect(page.getByRole('link', { name: summary })).toBeVisible()
  await expect(page.getByRole('link', { name: /チームの確認/ })).toHaveCount(1)
})

test('a request of a type a team handles arrives with that team and a member as assignee', async ({
  page,
  signIn,
}) => {
  const key = `TR${String(Date.now() % 1_000_000)}`
  await signIn('admin', 'admin/support-desks')
  await page.getByRole('button', { name: '新しいサポート窓口' }).click()
  await page.getByLabel('名前').fill('振り分けのサポート窓口')
  await page.getByLabel('キー').fill(key)
  await page.getByLabel('主管部').selectOption('ネットワーク部')
  await page.getByRole('button', { name: '作成' }).click()
  await page.getByRole('button', { name: /新しいリクエストタイプ/ }).click()
  await page.getByLabel('リクエストタイプ名').fill('回線の不調')
  await page.getByRole('button', { name: '保存' }).click()
  await expect(page.getByRole('button', { name: /回線の不調/ })).toBeVisible()

  await page.getByRole('link', { name: 'チーム' }).click()
  await page.getByRole('button', { name: 'チームを追加' }).click()
  await page.getByLabel('チームの名前').fill('回線')
  await page.getByRole('checkbox', { name: 'エージェント 花子' }).check()
  await page.getByLabel('担当者の割り当て').selectOption({ label: 'メンバーに順番に割り当てる' })
  await page.getByRole('checkbox', { name: '回線の不調' }).check()
  await page
    .locator('form')
    .filter({ has: page.getByLabel('チームの名前') })
    .getByRole('button', { name: '保存' })
    .click()
  await expect(page.getByText('受け持ち: 回線の不調')).toBeVisible()
  await signOut(page)

  await signIn('customer', `portal/${key}`)
  await page.getByRole('link', { name: /回線の不調/ }).click()
  await page.getByLabel('要約').fill('社内の Wi-Fi がつながらない')
  await page.getByRole('button', { name: '送信' }).click()
  await expect(page.getByText('社内の Wi-Fi がつながらない')).toBeVisible()
  const requestKey = page.url().split('/').at(-1) ?? ''
  await signOut(page)

  await signIn('agent', `queue/${requestKey}`)
  await expect(page.getByLabel('担当チーム').locator('option:checked')).toHaveText('回線')
  await expect(page.getByLabel('担当者', { exact: true }).locator('option:checked')).toHaveText(
    'エージェント 花子',
  )
})
