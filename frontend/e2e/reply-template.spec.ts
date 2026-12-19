import { expect, test, openReplyTool } from './fixtures'

test('an agent saves a reply template and pastes it into a reply filled in for the request', async ({
  page,
  request,
  signIn,
}) => {
  const stamp = String(Date.now())
  const summary = `テンプレートの確認 ${stamp}`
  const name = `お詫び ${stamp}`
  const raw = [
    `Message-ID: <${stamp}@reply-template.e2e.example>`,
    'From: customer@example.com',
    'To: net@support.my-itsm.example',
    `Subject: =?UTF-8?B?${Buffer.from(summary).toString('base64')}?=`,
    'Content-Type: text/plain; charset=UTF-8',
    '',
    '返信のテンプレートを試します',
  ].join('\r\n')
  const mailed = await request.post('api/inbound-mail', {
    headers: { Authorization: 'Bearer dev-inbound-mail-token', 'Content-Type': 'message/rfc822' },
    data: raw,
  })
  expect(mailed.ok()).toBe(true)

  await signIn('network.lead', 'reply-templates/NET')
  await page.getByRole('button', { name: 'テンプレートを追加' }).click()
  await page.getByLabel('名前').fill(name)
  await page.getByLabel('本文').fill('{報告者} 様、{依頼番号} の件でお待たせしています。{自分}')
  await page.getByRole('button', { name: '保存' }).click()
  await expect(page.getByRole('heading', { name })).toBeVisible()

  await page.goto('queue?view=open')
  await page.getByRole('link', { name: summary }).click()
  await expect(page).toHaveURL(/\/queue\/[A-Z][A-Z0-9]*-\d+$/)
  const key = new URL(page.url()).pathname.split('/').at(-1) ?? ''
  await openReplyTool(page, 'テンプレート')
  const finder = page.getByRole('region', { name: '返信のテンプレート' })
  await finder.getByRole('searchbox').fill(stamp)
  await finder.getByRole('button', { name: `${name} を返信に貼り付け` }).click()
  const reply = page.getByRole('textbox', { name: '返信', exact: true })
  await expect(reply).toHaveValue(
    `顧客 一郎 様、${key} の件でお待たせしています。ネットワーク 責任者`,
  )
  await page.getByRole('button', { name: '返信する' }).click()
  await expect(page.getByText(`顧客 一郎 様、${key} の件でお待たせしています。`)).toBeVisible()

  await openReplyTool(page, 'テンプレート')
  await finder.getByRole('link', { name: 'テンプレートを管理' }).click()
  await page.getByRole('button', { name: `${name} を削除` }).click()
  await page.getByRole('button', { name: `${name} を本当に削除` }).click()
  await expect(page.getByRole('heading', { name })).toHaveCount(0)
})
