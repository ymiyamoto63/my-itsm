import { readFile } from 'node:fs/promises'
import { expect, test } from './fixtures'

test('an agent downloads the narrowed queue as a CSV file', async ({ page, request, signIn }) => {
  const summary = `書き出しの確認 ${String(Date.now())}`
  const raw = [
    `Message-ID: <${String(Date.now())}@export.e2e.example>`,
    'From: customer@example.com',
    'To: net@support.my-itsm.example',
    `Subject: =?UTF-8?B?${Buffer.from(summary).toString('base64')}?=`,
    'Content-Type: text/plain; charset=UTF-8',
    '',
    '書き出し',
  ].join('\r\n')
  const mailed = await request.post('api/inbound-mail', {
    headers: { Authorization: 'Bearer dev-inbound-mail-token', 'Content-Type': 'message/rfc822' },
    data: raw,
  })
  expect(mailed.ok()).toBe(true)

  await signIn('network.lead', 'queue?view=open')
  await expect(page.getByRole('link', { name: summary })).toBeVisible()

  const download = page.waitForEvent('download')
  await page.getByRole('link', { name: 'CSV で書き出す' }).click()
  const file = await download
  expect(file.suggestedFilename()).toBe('queue.csv')
  const csv = await readFile(await file.path(), 'utf8')
  expect(csv.startsWith(`${String.fromCharCode(0xfeff)}"キー","件名"`)).toBe(true)
  expect(csv).toContain(`"${summary}"`)
})

test('an agent downloads the report of a service as a CSV file', async ({ page, signIn }) => {
  await signIn('network.lead', '')
  await page.getByRole('link', { name: '依頼の統計', exact: true }).click()
  await page
    .getByRole('combobox', { name: /^サービス/ })
    .selectOption({ label: 'ネットワーク (NET)' })
  await page.getByRole('button', { name: '直近 7 日' }).click()

  const download = page.waitForEvent('download')
  await page.getByRole('link', { name: 'CSV で書き出す' }).click()
  const file = await download
  expect(file.suggestedFilename()).toBe('report-NET.csv')
  const lines = (await readFile(await file.path(), 'utf8')).split('\r\n')
  expect(lines[0]).toBe(`${String.fromCharCode(0xfeff)}"集計","項目","件数"`)
  expect(lines.filter((line) => line.startsWith('"作成",'))).toHaveLength(7)
})
