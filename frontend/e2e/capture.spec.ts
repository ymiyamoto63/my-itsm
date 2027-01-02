import { expect, signOut, test, openSection } from './fixtures'

test('an agent turns a resolved request into a draft article', async ({ page, signIn }) => {
  const summary = `共有フォルダが開けない ${String(Date.now())}`
  await signIn('customer', 'portal/NET')
  await page.getByRole('link', { name: /通信の障害/ }).click()
  await page.getByLabel('件名').fill(summary)
  await page.getByLabel('影響の大きさ').selectOption('自分だけ')
  await page.getByRole('button', { name: '送信' }).click()
  await expect(page).toHaveURL(/\/requests\/NET-\d+$/)
  const key = page.url().split('/').at(-1) ?? ''
  await signOut(page)

  await signIn('network.lead', `queue/${key}`)
  const card = page.getByRole('region', { name: 'ナレッジにする' })
  await openSection(page, 'ナレッジにする')
  await expect(card).toContainText('依頼を解決すると、この依頼から記事の下書きを作れます。')
  await expect(card.getByRole('button', { name: 'この依頼から記事を作る' })).toHaveCount(0)

  await page
    .getByRole('textbox', { name: '返信' })
    .fill('ネットワークドライブを割り当て直すと開けます')
  await page.getByRole('button', { name: '返信する' }).click()
  await expect(page.getByText('ネットワークドライブを割り当て直すと開けます')).toBeVisible()
  await page.getByRole('button', { name: '解決済み' }).click()
  await card.getByRole('button', { name: 'この依頼から記事を作る' }).click()

  await expect(page).toHaveURL(/\/knowledge\/NET\?article=/)
  await expect(page.getByLabel('タイトル')).toHaveValue(summary)
  await expect(page.getByLabel('本文')).toHaveValue(
    /## 対応\nネットワークドライブを割り当て直すと開けます/,
  )

  await page.goto(`queue/${key}`)
  await expect(
    page.getByRole('region', { name: 'ナレッジにする' }).getByRole('button', { name: summary }),
  ).toBeVisible()
})
