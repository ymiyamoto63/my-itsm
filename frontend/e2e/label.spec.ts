import { type APIRequestContext } from '@playwright/test'
import { expect, statusMessage, test } from './fixtures'

async function mail(request: APIRequestContext, summary: string) {
  const stamp = `${String(Date.now())}.${String(Math.random()).slice(2)}`
  const raw = [
    `Message-ID: <${stamp}@label.e2e.example>`,
    'From: customer@example.com',
    'To: net@support.my-itsm.example',
    `Subject: =?UTF-8?B?${Buffer.from(summary).toString('base64')}?=`,
    'Content-Type: text/plain; charset=UTF-8',
    '',
    'ラベルの確認',
  ].join('\r\n')
  const mailed = await request.post('api/inbound-mail', {
    headers: { Authorization: 'Bearer dev-inbound-mail-token', 'Content-Type': 'message/rfc822' },
    data: raw,
  })
  expect(mailed.ok()).toBe(true)
}

test('an agent labels requests and narrows the queue by a label', async ({
  page,
  request,
  signIn,
}) => {
  const stamp = String(Date.now())
  const first = `ラベル付け 1 ${stamp}`
  const second = `ラベル付け 2 ${stamp}`
  const label = `vpn-${stamp}`
  const bulkLabel = `today-${stamp}`
  await mail(request, first)
  await mail(request, second)

  await signIn('network.lead', 'queue?view=open')
  await page.getByRole('link', { name: first }).click()
  const editor = page.getByLabel('ラベル', { exact: true })
  await editor.fill(`${label} two-words`)
  await editor.press('Enter')
  const controls = page.getByRole('complementary')
  await expect(controls.getByRole('button', { name: `ラベル「${label}」を外す` })).toBeVisible()
  await controls.getByRole('button', { name: 'ラベル「two-words」を外す' }).click()
  await expect(controls.getByRole('button', { name: 'ラベル「two-words」を外す' })).toHaveCount(0)
  await expect(page.getByText(`ラベルを「${label}」にしました`)).toBeVisible()

  await page.goto('queue?view=open')
  await expect(page.getByRole('row', { name: new RegExp(first) })).toContainText(label)
  const filters = page.getByRole('group', { name: '絞り込み' })
  await filters.getByRole('button', { name: /ラベル/ }).click()
  await page.getByRole('checkbox', { name: label }).check()
  await page.keyboard.press('Escape')
  await expect(page.getByRole('link', { name: first })).toBeVisible()
  await expect(page.getByRole('link', { name: second })).toHaveCount(0)

  await page.goto('queue?view=open')
  for (const summary of [first, second]) {
    await page
      .getByRole('row', { name: new RegExp(summary) })
      .getByRole('checkbox')
      .check()
  }
  await page.getByRole('textbox', { name: '追加するラベル' }).fill(bulkLabel)
  await page.getByRole('button', { name: '2 件に適用' }).click()
  await expect(statusMessage(page)).toContainText('2 件を変更しました。')
  await expect(page.getByRole('row', { name: new RegExp(first) })).toContainText(bulkLabel)
  await expect(page.getByRole('row', { name: new RegExp(second) })).toContainText(bulkLabel)
})
