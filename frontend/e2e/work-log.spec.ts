import { expect, test, openSection } from './fixtures'

test('an agent logs time on a request, corrects it and sees it in the work report', async ({
  page,
  request,
  signIn,
}) => {
  const stamp = String(Date.now())
  const summary = `作業時間の確認 ${stamp}`
  const raw = [
    `Message-ID: <${stamp}@work-log.e2e.example>`,
    'From: customer@example.com',
    'To: net@support.my-itsm.example',
    `Subject: =?UTF-8?B?${Buffer.from(summary).toString('base64')}?=`,
    'Content-Type: text/plain; charset=UTF-8',
    '',
    '作業時間を試します',
  ].join('\r\n')
  const mailed = await request.post('api/inbound-mail', {
    headers: { Authorization: 'Bearer dev-inbound-mail-token', 'Content-Type': 'message/rfc822' },
    data: raw,
  })
  expect(mailed.ok()).toBe(true)

  await signIn('network.lead', 'queue?view=open')
  await page.getByRole('link', { name: summary }).click()
  const card = page.getByRole('region', { name: '作業時間' })
  await openSection(page, '作業時間')
  await expect(card.getByText('合計 0分')).toBeVisible()

  await card.getByRole('button', { name: '作業時間を記録' }).click()
  await card.getByLabel('時間').fill('abc')
  await card.getByRole('button', { name: '保存' }).click()
  await expect(card.getByText('1 分から 24 時間までで入力してください。')).toBeVisible()
  await card.getByLabel('時間').fill('1h 30m')
  await expect(card.getByText('1時間30分')).toBeVisible()
  await card.getByLabel('メモ').fill(`調査 ${stamp}`)
  await card.getByRole('button', { name: '保存' }).click()
  await expect(card.getByText('合計 1時間30分')).toBeVisible()
  await expect(card.getByText(`調査 ${stamp}`)).toBeVisible()

  await card.getByRole('button', { name: /の 1時間30分 を編集$/ }).click()
  await card.getByLabel('時間').fill('2時間')
  await card.getByRole('button', { name: '保存' }).click()
  await expect(card.getByText('合計 2時間')).toBeVisible()

  await card.getByRole('link', { name: '作業時間のレポート' }).click()
  await expect(page.getByRole('heading', { name: '作業時間のレポート' })).toBeVisible()
  await expect(page.getByRole('link', { name: new RegExp(summary) })).toBeVisible()

  await page.getByRole('link', { name: new RegExp(summary) }).click()
  await page
    .getByRole('region', { name: '作業時間' })
    .getByRole('button', { name: /の 2時間 を削除$/ })
    .click()
  await expect(page.getByRole('region', { name: '作業時間' }).getByText('合計 0分')).toBeVisible()
})
