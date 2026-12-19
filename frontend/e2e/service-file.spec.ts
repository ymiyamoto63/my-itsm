import { contractService, createService, expect, signOut, test } from './fixtures'

test('a customer downloads a file the department hands out', async ({ page, signIn }) => {
  await signIn('customer', 'portal/NET')
  const files = page.getByRole('region', { name: '配布ファイル' })
  const sample = files.getByRole('link', { name: 'VPN クライアントの設定例 をダウンロード' })
  await expect(sample).toBeVisible()
  await expect(files.getByRole('button', { name: 'ファイルを追加' })).toHaveCount(0)
  const download = page.waitForEvent('download')
  await sample.click()
  expect((await download).suggestedFilename()).toBe('vpn-client-settings.txt')
})

test('a file for every customer waits for another lead to approve it', async ({ page, signIn }) => {
  const title = `移行の手順書 ${String(Date.now())}`
  await signIn('admin')
  const key = await createService(page, '配布ファイル', 'クラウド部')
  await page.getByRole('button', { name: /リクエストタイプを追加/ }).click()
  await page.getByLabel('リクエストタイプ名').fill('構成の変更')
  await page.getByLabel('作業の種類').selectOption({ label: '変更' })
  await page.getByRole('button', { name: '保存' }).click()
  await expect(page.getByRole('button', { name: /構成の変更/ })).toBeVisible()
  await contractService(page, '配布ファイル')
  await signOut(page)

  await signIn('cloud.regular', `portal/${key}`)
  const files = page.getByRole('region', { name: '配布ファイル' })
  await files.getByRole('button', { name: 'ファイルを追加' }).click()
  await files.getByLabel('ファイル', { exact: true }).setInputFiles({
    name: '手順書.txt',
    mimeType: 'text/plain',
    buffer: Buffer.from('手順'),
  })
  await files.getByLabel('手順書.txt の題名').fill(title)
  await files.getByRole('radio', { name: 'サービスを契約している顧客' }).check()
  await files.getByRole('button', { name: '1 件を登録する' }).click()
  const item = files.getByRole('row').filter({ hasText: title })
  await expect(item.getByText('承認待ち')).toBeVisible()
  await signOut(page)

  await signIn('customer', `portal/${key}`)
  await expect(page.getByRole('link', { name: `${title} をダウンロード` })).toHaveCount(0)
  await signOut(page)

  await signIn('cloud.lead')
  await page.getByRole('link', { name: '承認', exact: true }).click()
  await page.getByRole('link', { name: new RegExp(`配布ファイルの公開: ${title}`) }).click()
  await expect(page.getByRole('link', { name: /手順書\.txt/ })).toBeVisible()
  await page.getByRole('button', { name: '承認する' }).click()
  await expect(page.getByText(/さんが承認しました/).first()).toBeVisible()
  await signOut(page)

  await signIn('customer', `portal/${key}`)
  await expect(page.getByRole('link', { name: `${title} をダウンロード` })).toBeVisible()
})
