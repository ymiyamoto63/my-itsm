import { confirmIn, expect, test } from './fixtures'
import { requirement } from './requirement'

test(
  'an admin sets how long data is kept and holds a company back from deletion',
  requirement('R59-1-1'),
  async ({ page, signIn }) => {
    await signIn('admin', 'admin/retention')
    const policy = page.getByRole('region', { name: '保存期間', exact: true })
    await expect(policy.getByText('いまは削除していません。')).toBeVisible()
    await policy.getByLabel('依頼 (年)').fill('5')
    await policy.getByLabel('添付ファイル (年)').fill('3')
    await policy.getByLabel('配布ファイル (公開の期限の後の日数)').fill('90')
    await policy.getByRole('button', { name: '削除を始める' }).click()
    await expect(page.getByRole('alertdialog')).toContainText(/配布ファイル [1-9]\d* 件/)
    await confirmIn(page, '削除を始める')
    await expect(policy.getByText(/次の削除で消える件数: 依頼 \d+ 件/)).toBeVisible()

    const holds = page.getByRole('region', { name: '削除の保留' })
    await holds.getByLabel('顧客企業').selectOption({ label: 'サンプル商事' })
    await holds.getByRole('button', { name: '保留する' }).first().click()
    const held = holds.getByRole('listitem').filter({ hasText: 'サンプル商事' })
    await expect(held).toContainText('管理者')
    await held.getByRole('button', { name: '解除' }).click()
    await confirmIn(page, '解除')
    await expect(held).toHaveCount(0)

    await policy.getByRole('button', { name: '削除を止める' }).click()
    await confirmIn(page, '削除を止める')
    await expect(policy.getByText('いまは削除していません。')).toBeVisible()

    await page.goto('admin/audit-log')
    await expect(page.getByText('データの保存期間を変更').first()).toBeVisible()
    await expect(page.getByText('削除の保留を追加').first()).toBeVisible()
  },
)
