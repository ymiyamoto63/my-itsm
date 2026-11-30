import { expect, test } from './fixtures'

test('an agent corrects a reply, deletes a note and the customer sees the correction', async ({
  page,
  signIn,
}) => {
  const summary = `コメントの手直し ${String(Date.now())}`
  await signIn('customer', '/portal/IT')
  await page.getByRole('link', { name: /PC・ソフトウェアのトラブル/ }).click()
  await page.getByLabel('要約').fill(summary)
  await page.getByLabel('影響の大きさ').selectOption('自分だけ')
  await page.getByRole('button', { name: '送信' }).click()
  await expect(page).toHaveURL(/\/requests\/IT-\d+$/)
  const portalUrl = page.url()
  const key = portalUrl.split('/').at(-1) ?? ''
  await page.getByRole('button', { name: 'ログアウト' }).click()

  await signIn('agent', `/queue/${key}`)
  await page.getByRole('textbox', { name: '返信' }).fill('再起動をおためしください')
  await page.getByRole('button', { name: '返信する' }).click()
  const reply = page.getByRole('listitem').filter({ hasText: '再起動をおためしください' })
  await reply.getByRole('button', { name: '編集' }).click()
  await page.getByRole('textbox', { name: 'コメントを編集' }).fill('再起動をお試しください')
  await page.getByRole('button', { name: '保存' }).click()
  const corrected = page.getByRole('listitem').filter({ hasText: '再起動をお試しください' })
  await expect(corrected.getByText('編集済み')).toBeVisible()

  await page.getByRole('radio', { name: '社内メモ' }).click()
  await page.getByRole('textbox', { name: '社内メモ' }).fill('別の依頼に書くはずだったメモ')
  await page.getByRole('button', { name: 'メモを残す' }).click()
  const note = page.getByRole('listitem').filter({ hasText: '別の依頼に書くはずだったメモ' })
  await note.getByRole('button', { name: '削除' }).click()
  await note.getByRole('button', { name: '本当に削除する' }).click()
  await expect(page.getByText('別の依頼に書くはずだったメモ')).toHaveCount(0)
  await expect(page.getByText('このコメントは削除されました。')).toBeVisible()
  await page.getByRole('button', { name: 'ログアウト' }).click()

  await signIn('customer', `/requests/${key}`)
  await expect(page.getByText('再起動をお試しください')).toBeVisible()
  await expect(page.getByText('編集済み')).toBeVisible()
  await expect(page.getByText('このコメントは削除されました。')).toHaveCount(0)
})
