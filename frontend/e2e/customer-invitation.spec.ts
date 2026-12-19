import { expect, statusMessage, test } from './fixtures'
import { requirement } from './requirement'

test(
  'a lead of the owning department invites a customer into a contracting organization',
  requirement(
    'R62-3-4',
    '責任者はメニューの「お客様の招待」から、契約している組織にお客様を招待する',
  ),
  async ({ page, signIn }) => {
    const email = `invited-${String(Date.now())}@example.com`
    await signIn('network.lead', 'my-work')
    await page.getByRole('link', { name: 'お客様の招待' }).first().click()
    await page.getByLabel('組織').selectOption({ label: 'サンプル商事 大阪支店 (サンプル商事)' })
    await page.getByLabel('メールアドレス').fill(email)
    await page.getByLabel('名前').fill('招待した お客様')
    await page.getByRole('button', { name: '招待する' }).click()
    await expect(statusMessage(page)).toContainText(
      `${email} に招待のメールを送り、サンプル商事 大阪支店 のメンバーにしました。`,
    )
  },
)
