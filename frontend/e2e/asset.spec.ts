import { expect, test } from './fixtures'

test('an agent records an asset and ties it to a request about it', async ({ page, signIn }) => {
  const stamp = String(Date.now())
  const assetName = `PC-${stamp}`
  const summary = `画面が映らない ${stamp}`

  await signIn('agent', '/portal/IT')
  await page.getByRole('link', { name: /PC・ソフトウェアのトラブル/ }).click()
  await page.getByLabel('要約').fill(summary)
  await page.getByLabel('影響の大きさ').selectOption('自分だけ')
  await page.getByRole('button', { name: '送信' }).click()
  await expect(page).toHaveURL(/\/requests\/IT-\d+$/)
  const key = page.url().split('/').at(-1) ?? ''

  await page.getByRole('link', { name: '資産', exact: true }).click()
  await page.getByRole('button', { name: '+ 資産を追加' }).click()
  const editor = page.getByRole('form', { name: '新しい資産' })
  await editor.getByLabel('種類').selectOption({ label: 'ノート PC' })
  await editor.getByLabel('名前').fill(assetName)
  await editor.getByLabel('利用者のメールアドレス').fill('customer@example.com')
  await editor.getByLabel('シリアル番号').fill(`SN-${stamp}`)
  await editor.getByRole('button', { name: '追加する' }).click()
  await expect(page).toHaveURL(/\/assets\/[0-9a-f-]+$/)
  await expect(page.getByRole('form', { name: assetName }).getByLabel('名前')).toHaveValue(
    assetName,
  )

  await page.goto(`/queue/${key}`)
  const card = page.getByRole('region', { name: '関係する資産' })
  await card.getByLabel('資産を探して結び付ける').fill(`SN-${stamp}`)
  await card.getByRole('button', { name: new RegExp(`${assetName} を結び付ける`) }).click()
  await card.getByRole('link', { name: new RegExp(assetName) }).click()

  const requests = page.getByRole('region', { name: '関係する依頼' })
  await expect(requests.getByRole('link', { name: new RegExp(summary) })).toBeVisible()
  await expect(requests.getByText(key)).toBeVisible()
})
