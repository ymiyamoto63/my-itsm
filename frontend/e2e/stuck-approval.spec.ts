import { expect, signOut, statusMessage, test } from './fixtures'
import { requirement } from './requirement'

test(
  'the staff see an approval nobody can decide in the queue and move it on by adding an approver',
  requirement(
    'R71-1-3',
    'スタッフはキューの行と依頼の承認の欄で止まった承認に気づき、承認者を足すと印が消えて承認できる',
  ),
  async ({ page, signIn }) => {
    const key = `SA${String(Date.now() % 1_000_000)}`
    const summary = `止まる承認 ${String(Date.now())}`
    await signIn('admin', 'services')
    await page.getByRole('button', { name: 'サービスを追加' }).click()
    await page.getByLabel('名前').fill('止まる承認')
    await page.getByLabel('キー').fill(key)
    await page.getByLabel('主管部').selectOption('システム管理部')
    await page.getByRole('button', { name: '作成' }).click()
    await page.getByRole('button', { name: /リクエストタイプを追加/ }).click()
    await page.getByLabel('リクエストタイプ名').fill('購入の申請')
    await page.getByRole('button', { name: '保存' }).click()
    await expect(page.getByRole('button', { name: /購入の申請/ })).toBeVisible()

    await page.getByRole('link', { name: 'ワークフロー' }).click()
    await page.getByRole('checkbox', { name: '「サポート待ち」で承認を求める' }).check()
    await page.getByLabel('承認者のメールアドレス').fill('customer3@example.com')
    await page.getByLabel('承認されたら').selectOption({ label: '対応中' })
    await page.getByLabel('却下されたら').selectOption({ label: '解決済み' })
    await page.getByRole('button', { name: '保存' }).click()
    await expect(statusMessage(page)).toHaveText('保存しました')
    await signOut(page)

    await signIn('customer', `portal/${key}`)
    await page.getByRole('link', { name: /購入の申請/ }).click()
    await page.getByLabel('件名').fill(summary)
    await page.getByRole('button', { name: '送信' }).click()
    await expect(page.getByRole('region', { name: '承認待ち' })).toBeVisible()
    await expect(page.getByText(/この承認は止まっています/)).toHaveCount(0)
    await signOut(page)

    await signIn('system.regular', 'queue?view=open')
    const row = page.getByRole('row', { name: new RegExp(summary) })
    await expect(row.getByText('承認が止まっています')).toBeVisible()
    await row.getByRole('link', { name: summary }).click()
    const waiting = page.getByRole('region', { name: '承認待ち' })
    await expect(waiting.getByText(/この承認は止まっています/)).toBeVisible()

    const approvers = page.getByRole('region', { name: '承認者', exact: true })
    await approvers.getByLabel('足す承認者のメールアドレス').fill('system.regular@example.com')
    await approvers.getByRole('button', { name: '足す' }).click()
    await expect(waiting.getByText(/この承認は止まっています/)).toHaveCount(0)
    await waiting.getByRole('button', { name: '承認する' }).click()
    await expect(page.getByRole('region', { name: '承認待ち' })).toHaveCount(0)
  },
)
