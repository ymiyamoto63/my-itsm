import { expect, test } from './fixtures'

test('an agent mentions a colleague in an internal note by picking them while typing', async ({
  page,
  request,
  signIn,
}) => {
  const stamp = String(Date.now())
  const summary = `メンションの確認 ${stamp}`
  const raw = [
    `Message-ID: <${stamp}@mention.e2e.example>`,
    'From: customer@example.com',
    'To: net@support.my-itsm.example',
    `Subject: =?UTF-8?B?${Buffer.from(summary).toString('base64')}?=`,
    'Content-Type: text/plain; charset=UTF-8',
    '',
    '相談したいことがあります',
  ].join('\r\n')
  const mailed = await request.post('api/inbound-mail', {
    headers: { Authorization: 'Bearer dev-inbound-mail-token', 'Content-Type': 'message/rfc822' },
    data: raw,
  })
  expect(mailed.ok()).toBe(true)

  await signIn('network.lead', 'queue?view=open')
  await page.getByRole('link', { name: summary }).click()
  await page.getByRole('radio', { name: '社内メモ' }).click()
  const note = page.getByRole('textbox', { name: '社内メモ' })
  await note.pressSequentially(`確認を @管理者`)
  const menu = page.getByRole('listbox', { name: 'メンションする人' })
  await expect(menu.getByRole('option', { name: '@管理者 太郎' })).toBeVisible()
  await note.press('Enter')
  await expect(menu).toHaveCount(0)
  await note.pressSequentially(`お願いします ${stamp}`)
  await expect(note).toHaveValue(`確認を @管理者 太郎 お願いします ${stamp}`)
  await page.getByRole('button', { name: 'メモを残す' }).click()

  const posted = page.getByRole('article').filter({ hasText: `お願いします ${stamp}` })
  await expect(posted).toContainText('メンション: 管理者 太郎')
})
