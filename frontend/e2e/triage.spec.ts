import { expect, test, openSection } from './fixtures'
import { requirement } from './requirement'

test(
  'an agent sets the priority from the impact and urgency guide',
  requirement(
    'R65-2-1',
    '優先度は 1 つだけで、影響度と緊急度のマスはその優先度に変える手助けとして、今の優先度のマスに印を付ける',
  ),
  async ({ page, request, signIn }) => {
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

    await signIn('network.lead', 'queue?view=open')
    await page.getByRole('link', { name: summary }).click()
    const card = page.getByRole('region', { name: '優先度の目安' })
    await openSection(page, '優先度の目安')

    await card.getByRole('button', { name: '影響度 高・緊急度 中: 高' }).click()
    await expect(page.getByLabel('優先度', { exact: true })).toHaveText('高')
    await expect(card.getByRole('button', { name: '影響度 高・緊急度 中: 高' })).toHaveAttribute(
      'aria-pressed',
      'true',
    )
    await expect(card.getByRole('button', { name: '影響度 中・緊急度 高: 高' })).toHaveAttribute(
      'aria-pressed',
      'true',
    )

    const priority = page.getByRole('button', { name: '優先度', exact: true })
    await priority.click()
    await page.getByRole('option', { name: '低', exact: true }).click()
    await expect(page.getByRole('listbox')).toBeHidden()
    await expect(priority).toHaveText('低')
    await expect(card.getByRole('button', { name: '影響度 低・緊急度 中: 低' })).toHaveAttribute(
      'aria-pressed',
      'true',
    )
    await expect(card.getByRole('button', { name: '影響度 高・緊急度 中: 高' })).toHaveAttribute(
      'aria-pressed',
      'false',
    )
    await page.reload()
    await expect(page.getByRole('button', { name: '優先度', exact: true })).toHaveText('低')
  },
)
