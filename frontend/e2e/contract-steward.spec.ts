import { confirmIn, expect, test } from './fixtures'
import { requirement } from './requirement'

test(
  'a lead of the owning department contracts the own service with a customer',
  requirement(
    'R62-2-4',
    '責任者はサービスの画面の「契約」で、自部門のサービスの契約を足して消せる',
  ),
  async ({ page, signIn }) => {
    await signIn('network.lead', 'services/NET?section=contracts')
    await page.getByLabel('契約先').selectOption({ label: 'サンプル商事 大阪支店' })
    await page.getByLabel('開始日').fill('2099-01-01')
    await page.getByLabel('終了日').fill('2099-12-31')
    await page.getByRole('button', { name: '契約を追加' }).click()
    const added = page.getByRole('listitem').filter({ hasText: '2099-01-01' })
    await expect(added).toContainText('サンプル商事 大阪支店')
    await expect(added).toContainText('開始前')
    await added.getByRole('button', { name: 'サンプル商事 大阪支店 の契約を削除' }).click()
    await confirmIn(page, '削除')
    await expect(page.getByRole('listitem').filter({ hasText: '2099-01-01' })).toHaveCount(0)
  },
)
