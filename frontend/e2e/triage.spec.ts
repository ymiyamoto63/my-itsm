import { expect, test, openSection } from './fixtures'

test('an agent picks the impact and urgency and the priority follows', async ({
  page,
  request,
  signIn,
}) => {
  const stamp = String(Date.now())
  const summary = `全社のメールが止まった ${stamp}`
  const raw = [
    `Message-ID: <${stamp}@triage.e2e.example>`,
    'From: customer@example.com',
    'To: net@support.my-itsm.example',
    `Subject: =?UTF-8?B?${Buffer.from(summary).toString('base64')}?=`,
    'Content-Type: text/plain; charset=UTF-8',
    '',
    '誰もメールを送れません',
  ].join('\r\n')
  const mailed = await request.post('api/inbound-mail', {
    headers: { Authorization: 'Bearer dev-inbound-mail-token', 'Content-Type': 'message/rfc822' },
    data: raw,
  })
  expect(mailed.ok()).toBe(true)

  await signIn('agent', 'queue?view=open')
  await page.getByRole('link', { name: summary }).click()
  const card = page.getByRole('region', { name: '影響度と緊急度' })
  await openSection(page, '影響度と緊急度')
  await expect(card.getByText('まだ決めていません。')).toBeVisible()

  await card.getByRole('button', { name: '影響度 高・緊急度 中: 高' }).click()
  await expect(card.getByText('影響度 高・緊急度 中 で、優先度は 高 です。')).toBeVisible()
  await expect(page.getByLabel('優先度', { exact: true })).toHaveText('高')

  await card.getByRole('button', { name: '影響度 高・緊急度 高: 最高' }).click()
  await expect(page.getByLabel('優先度', { exact: true })).toHaveText('最高')
  await expect(card.getByRole('button', { name: '影響度 高・緊急度 高: 最高' })).toHaveAttribute(
    'aria-pressed',
    'true',
  )

  const priority = page.getByRole('button', { name: '優先度', exact: true })
  await priority.focus()
  await page.keyboard.press('Enter')
  await expect(page.getByRole('option', { name: '最高', exact: true })).toBeFocused()
  for (const next of ['高', '中', '低']) {
    await page.keyboard.press('ArrowDown')
    await expect(page.getByRole('option', { name: next, exact: true })).toBeFocused()
  }
  await page.keyboard.press('Enter')
  await expect(page.getByRole('listbox')).toBeHidden()
  await expect(priority).toHaveText('低')
  await expect(
    card.getByText('優先度をあとから手で変えたので、マスの優先度と違います。'),
  ).toBeVisible()
  await page.reload()
  await expect(
    page
      .getByRole('region', { name: '影響度と緊急度' })
      .getByText('影響度 高・緊急度 高 で、優先度は 最高 です。'),
  ).toBeVisible()
})
