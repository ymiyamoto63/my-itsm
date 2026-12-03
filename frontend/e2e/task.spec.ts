import { expect, test } from './fixtures'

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
    'To: it@support.my-itsm.example',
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
