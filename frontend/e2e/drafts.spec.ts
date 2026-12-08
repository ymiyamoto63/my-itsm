import { expect, statusMessage, test } from './fixtures'

test('a customer is asked before leaving a half-written request and keeps a half-written reply', async ({
  page,
  signIn,
}) => {
  const summary = `下書きの確認 ${String(Date.now())}`
  await signIn('customer')
  await page.getByRole('link', { name: /ネットワーク/ }).click()
  await page.getByRole('link', { name: /アカウントの申請/ }).click()

  await page.getByRole('button', { name: '送信' }).click()
  await expect(page.getByLabel('件名')).toBeFocused()

  await page.getByLabel('件名').fill(summary)
  await page.getByRole('link', { name: '← ネットワーク' }).click()
  const dialog = page.getByRole('alertdialog')
  await expect(dialog).toContainText('送っていない依頼の内容があります。')
  await dialog.getByRole('button', { name: 'キャンセル' }).click()
  await expect(page.getByLabel('件名')).toHaveValue(summary)

  await page.getByLabel('対象のシステム').selectOption('ログ検索')
  await page.getByLabel('申請の理由').fill('下書きを確かめるため')
  await page.getByRole('button', { name: '送信' }).click()
  await expect(statusMessage(page)).toContainText('依頼を受け付けました')

  const reply = page.getByRole('textbox', { name: '返信' })
  await reply.fill('あとで続きを書きます')
  await expect(page.getByText('書きかけはこのブラウザーに残ります')).toBeVisible()
  await page.reload()
  await expect(reply).toHaveValue('あとで続きを書きます')
  await page.getByRole('button', { name: '返信する' }).click()
  await expect(reply).toHaveValue('')
  await page.reload()
  await expect(reply).toHaveValue('')
})
