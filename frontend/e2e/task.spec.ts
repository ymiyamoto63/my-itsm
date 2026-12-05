import { expect, signOut, test } from './fixtures'

test('an agent splits a request into tasks for teams and completes them', async ({
  page,
  request,
  signIn,
}) => {
  const stamp = String(Date.now())
  const summary = `入社の準備 ${stamp}`
  const raw = [
    `Message-ID: <${stamp}@task.e2e.example>`,
    'From: customer@example.com',
    'To: net@support.my-itsm.example',
    `Subject: =?UTF-8?B?${Buffer.from(summary).toString('base64')}?=`,
    'Content-Type: text/plain; charset=UTF-8',
    '',
    '新しいメンバーの準備をお願いします',
  ].join('\r\n')
  const mailed = await request.post('api/inbound-mail', {
    headers: { Authorization: 'Bearer dev-inbound-mail-token', 'Content-Type': 'message/rfc822' },
    data: raw,
  })
  expect(mailed.ok()).toBe(true)

  await signIn('agent', 'queue?view=open')
  await page.getByRole('link', { name: summary }).click()
  const card = page.getByRole('region', { name: 'タスク' })
  await expect(card.getByText('タスクはまだありません。')).toBeVisible()

  await card.getByLabel('新しいタスク', { exact: true }).fill('アカウントを作る')
  await card.getByLabel('新しいタスクのチーム').selectOption({ label: 'アカウント' })
  await card.getByLabel('新しいタスクの担当者').selectOption({ label: 'エージェント 花子' })
  await card.getByRole('button', { name: 'タスクを追加' }).click()
  await expect(card.getByText('0 / 1 完了')).toBeVisible()
  await card.getByLabel('新しいタスク', { exact: true }).fill('PC を用意する')
  await card.getByRole('button', { name: 'タスクを追加' }).click()
  await expect(card.getByText('0 / 2 完了')).toBeVisible()
  await expect(card.getByLabel('タスク「アカウントを作る」のチーム')).toHaveValue(/.+/)

  await card.getByLabel('タスク「アカウントを作る」の状態').selectOption({ label: '完了' })
  await expect(card.getByText('1 / 2 完了')).toBeVisible()

  await card.getByRole('button', { name: 'タスク「PC を用意する」を削除' }).click()
  await expect(card.getByText('1 / 1 完了')).toBeVisible()
  await page.reload()
  await expect(
    page.getByRole('region', { name: 'タスク' }).getByLabel('タスク「アカウントを作る」の状態'),
  ).toHaveValue('DONE')
})

test('an agent finds the tasks given to them and to their team', async ({
  page,
  request,
  signIn,
}) => {
  const stamp = String(Date.now())
  const summary = `タスクの一覧 ${stamp}`
  const raw = [
    `Message-ID: <${stamp}@task-list.e2e.example>`,
    'From: customer@example.com',
    'To: net@support.my-itsm.example',
    `Subject: =?UTF-8?B?${Buffer.from(summary).toString('base64')}?=`,
    'Content-Type: text/plain; charset=UTF-8',
    '',
    'タスクの一覧を試します',
  ].join('\r\n')
  const mailed = await request.post('api/inbound-mail', {
    headers: { Authorization: 'Bearer dev-inbound-mail-token', 'Content-Type': 'message/rfc822' },
    data: raw,
  })
  expect(mailed.ok()).toBe(true)

  await signIn('agent', 'queue?view=open')
  await page.getByRole('link', { name: summary }).click()
  const card = page.getByRole('region', { name: 'タスク' })
  await card.getByLabel('新しいタスク', { exact: true }).fill(`自分の作業 ${stamp}`)
  await card.getByLabel('新しいタスクの担当者').selectOption({ label: 'エージェント 花子' })
  await card.getByRole('button', { name: 'タスクを追加' }).click()
  await expect(card.getByText('0 / 1 完了')).toBeVisible()
  await card.getByLabel('新しいタスク', { exact: true }).fill(`チームの作業 ${stamp}`)
  await card.getByLabel('新しいタスクのチーム').selectOption({ label: '回線' })
  await card.getByRole('button', { name: 'タスクを追加' }).click()
  await expect(card.getByText('0 / 2 完了')).toBeVisible()

  await page
    .getByRole('navigation', { name: 'メインメニュー' })
    .getByRole('link', { name: 'タスク' })
    .click()
  await expect(page.getByRole('heading', { name: 'タスク', level: 1 })).toBeVisible()
  await expect(page.getByText(`自分の作業 ${stamp}`)).toBeVisible()
  await expect(page.getByText(`チームの作業 ${stamp}`)).toBeHidden()

  await page.getByRole('link', { name: '自分のチーム' }).click()
  await expect(page.getByText(`チームの作業 ${stamp}`)).toBeVisible()
  await page
    .getByRole('link', { name: new RegExp(summary) })
    .first()
    .click()
  await expect(page.getByRole('region', { name: 'タスク' })).toBeVisible()
})

test('a request type starts each request with its tasks, and they hold off the resolution', async ({
  page,
  signIn,
}) => {
  const key = `TK${String(Date.now() % 1_000_000)}`
  const summary = `新しいメンバー ${String(Date.now())}`
  await signIn('admin', 'admin/support-desks')
  await page.getByRole('button', { name: '新しいサポート窓口' }).click()
  await page.getByLabel('名前').fill('入社のサポート窓口')
  await page.getByLabel('キー').fill(key)
  await page.getByLabel('主管部').selectOption('ネットワーク部')
  await page.getByRole('button', { name: '作成' }).click()
  await page.getByRole('button', { name: /新しいリクエストタイプ/ }).click()
  await page.getByLabel('リクエストタイプ名').fill('入社の準備')
  await page.getByRole('button', { name: '保存', exact: true }).click()
  await expect(page.getByRole('button', { name: /入社の準備/ })).toBeVisible()

  const templates = page.getByRole('region', { name: 'タスクのひな形' })
  await expect(templates.getByText('ひな形はありません。')).toBeVisible()
  await templates.getByRole('button', { name: 'タスクを足す' }).click()
  await templates.getByLabel('1 番目のタスク', { exact: true }).fill('アカウントを作る')
  await templates.getByRole('button', { name: 'ひな形を保存' }).click()
  await expect(templates.getByRole('status')).toHaveText('保存しました。')
  await signOut(page)

  await signIn('customer', `portal/${key}`)
  await page.getByRole('link', { name: /入社の準備/ }).click()
  await page.getByLabel('要約').fill(summary)
  await page.getByRole('button', { name: '送信' }).click()
  await expect(page.getByText(summary).first()).toBeVisible()
  await signOut(page)

  await signIn('agent', 'queue')
  await page.goto(`queue/${key}-1`)
  const card = page.getByRole('region', { name: 'タスク' })
  await expect(card.getByText('0 / 1 完了')).toBeVisible()
  await expect(page.getByRole('button', { name: '解決済み' })).toBeDisabled()
  await expect(
    page.getByText('完了していないタスクがあるため、解決やクローズにはできません。'),
  ).toBeVisible()

  await card.getByLabel('タスク「アカウントを作る」の状態').selectOption({ label: '完了' })
  await expect(card.getByText('1 / 1 完了')).toBeVisible()
  await page.getByRole('button', { name: '解決済み' }).click()
  await expect(page.getByRole('button', { name: '解決済み' })).toHaveCount(0)
})
