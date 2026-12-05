import { type APIRequestContext } from '@playwright/test'
import { expect, test } from './fixtures'

async function sendMail(request: APIRequestContext, subject: string, text: string) {
  const encode = (value: string) => Buffer.from(value).toString('base64')
  const raw = [
    `Message-ID: <${String(Date.now())}.${String(Math.random())}@e2e.example>`,
    'From: Customer <customer@example.com>',
    'To: NET <net@support.my-itsm.example>',
    `Subject: =?UTF-8?B?${encode(subject)}?=`,
    'MIME-Version: 1.0',
    'Content-Type: text/plain; charset=UTF-8',
    'Content-Transfer-Encoding: base64',
    '',
    encode(text),
  ].join('\r\n')
  const response = await request.post('api/inbound-mail', {
    headers: { Authorization: 'Bearer dev-inbound-mail-token', 'Content-Type': 'message/rfc822' },
    data: raw,
  })
  expect(response.ok()).toBe(true)
  return (await response.json()) as { outcome: string; request: string }
}

test('a mail to the support desk address becomes a request and its reply a comment', async ({
  page,
  request,
  signIn,
}) => {
  const summary = `メールで届いた依頼 ${String(Date.now())}`
  const created = await sendMail(request, summary, 'プリンターから印刷できません')
  expect(created.outcome).toBe('CREATED')

  await signIn('customer', `requests/${created.request}`)
  await expect(page.getByRole('heading', { name: summary })).toBeVisible()
  await expect(page.getByText('プリンターから印刷できません')).toBeVisible()

  const replied = await sendMail(
    request,
    `Re: [${created.request}] 依頼を受け付けました`,
    '別のプリンターでも同じでした\n\n担当者 wrote:\n> 確認します\n',
  )
  expect(replied).toEqual({ outcome: 'COMMENTED', request: created.request })

  await page.reload()
  await expect(page.getByText('別のプリンターでも同じでした')).toBeVisible()
  await expect(page.getByText('確認します')).toHaveCount(0)
})

test('an admin turns on email for a new support desk', async ({ page, signIn }) => {
  const key = `MAIL${String(Date.now() % 1_000_000)}`
  await signIn('admin', 'admin/support-desks')
  await page.getByRole('button', { name: '新しいサポート窓口' }).click()
  await page.getByLabel('名前').fill('メールの確認')
  await page.getByLabel('キー').fill(key)
  await page.getByLabel('主管部').selectOption('ネットワーク部')
  await page.getByRole('button', { name: '作成' }).click()
  await page.getByRole('button', { name: '新しいリクエストタイプ' }).click()
  await page.getByLabel('リクエストタイプ名').fill('メールの問い合わせ')
  await page.getByRole('button', { name: '保存' }).click()
  await expect(page.getByRole('button', { name: /メールの問い合わせ/ })).toBeVisible()

  await page.getByRole('link', { name: 'メール', exact: true }).click()
  await page.getByLabel('メールで依頼を受け付ける').check()
  await page.getByLabel('受付アドレス').fill(`${key.toLowerCase()}@support.my-itsm.example`)
  await page
    .getByLabel('メールから作る依頼のリクエストタイプ')
    .selectOption({ label: 'メールの問い合わせ' })
  await page.getByRole('button', { name: '保存' }).click()
  await expect(page.getByRole('status')).toHaveText('メールの受付を保存しました')

  await page.reload()
  await expect(page.getByLabel('受付アドレス')).toHaveValue(
    `${key.toLowerCase()}@support.my-itsm.example`,
  )
  await expect(
    page.getByLabel('メールから作る依頼のリクエストタイプ').locator('option:checked'),
  ).toHaveText('メールの問い合わせ')
})

test('the network support desk receives mail at its seeded address', async ({ page, signIn }) => {
  await signIn('admin', 'admin/support-desks/NET?section=email')

  await expect(page.getByLabel('メールで依頼を受け付ける')).toBeChecked()
  await expect(page.getByLabel('受付アドレス')).toHaveValue('net@support.my-itsm.example')
  await expect(
    page.getByLabel('メールから作る依頼のリクエストタイプ').locator('option:checked'),
  ).toHaveText('通信の障害')
})
