import { expect, test } from './fixtures'

test('an admin rewords and turns off what customers receive', async ({ page, signIn }) => {
  const key = `CN${String(Date.now() % 1_000_000)}`
  await signIn('admin', 'admin/support-desks')
  await page.getByRole('button', { name: '新しいサポート窓口' }).click()
  await page.getByLabel('名前').fill('通知のサポート窓口')
  await page.getByLabel('キー').fill(key)
  await page.getByLabel('主管部').selectOption('ネットワーク部')
  await page.getByRole('button', { name: '作成' }).click()
  await page.getByRole('link', { name: 'お客様への通知' }).click()

  const submitted = page.getByRole('form', { name: '依頼の受付' })
  await submitted.getByLabel('件名').fill('{{summary}} を承りました')
  await expect(submitted.getByRole('figure', { name: 'プレビュー' })).toContainText(
    '[IT-12] VPN につながらない を承りました',
  )
  await submitted.getByLabel('本文').fill('{{name}} 様\n{{comment}}')
  await expect(submitted.getByRole('alert')).toHaveText(
    'この通知では使えない差し込みがあります: comment',
  )
  await expect(submitted.getByRole('button', { name: '保存' })).toBeDisabled()
  await submitted.getByLabel('本文').fill('{{name}} 様\nご連絡ありがとうございます。\n{{link}}')
  await expect(submitted.getByRole('figure', { name: 'プレビュー' })).toContainText('山田 花子 様')
  await submitted.getByRole('button', { name: '保存' }).click()
  await expect(submitted.getByRole('status')).toHaveText('通知を保存しました')

  const status = page.getByRole('form', { name: 'ステータスの変更' })
  await status.getByLabel('送る').uncheck()
  await expect(status.getByText('この出来事ではお客様にメールを送りません。')).toBeVisible()
  await status.getByRole('button', { name: '保存' }).click()
  await expect(status.getByRole('status')).toHaveText('通知を保存しました')

  await page.reload()
  await expect(submitted.getByLabel('件名')).toHaveValue('{{summary}} を承りました')
  await expect(status.getByLabel('送る')).not.toBeChecked()
  await submitted.getByRole('button', { name: '既定の文面に戻す' }).click()
  await expect(submitted.getByLabel('件名')).toHaveValue('依頼を受け付けました: {{summary}}')
  await expect(submitted.getByRole('button', { name: '既定の文面に戻す' })).toHaveCount(0)
})
