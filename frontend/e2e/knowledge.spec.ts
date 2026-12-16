import { crc32 } from 'node:zlib'
import { expect, openReplyTool, signOut, statusMessage, test } from './fixtures'

test('customers read the articles agents publish', async ({ page, signIn }) => {
  const title = `Wi-Fi が遅いとき ${String(Date.now())}`
  await signIn('network.lead')
  await page.getByRole('link', { name: 'ナレッジ' }).click()
  await page.getByRole('link', { name: 'ネットワーク' }).click()
  await page.getByRole('button', { name: /記事を追加/ }).click()
  await page.getByLabel('タイトル').fill(title)
  await page
    .getByLabel('本文')
    .fill('ルーターの近くに移動してください。\n改善しなければ依頼を送ってください。')
  await page.getByRole('button', { name: '記事を作成' }).click()
  const listed = page.getByRole('button', { name: new RegExp(title) })
  await expect(listed).toContainText('下書き')
  await signOut(page)

  await signIn('customer', 'portal/NET')
  await expect(page.getByRole('link', { name: /VPN につながらないとき/ })).toBeVisible()
  await expect(page.getByRole('link', { name: new RegExp(title) })).toHaveCount(0)
  await signOut(page)

  await signIn('network.lead', 'knowledge/NET')
  await page.getByRole('button', { name: new RegExp(title) }).click()
  await page.getByRole('checkbox', { name: /ポータルに公開する/ }).check()
  await page.getByRole('button', { name: '保存' }).click()
  await expect(listed).toContainText('公開中')
  await signOut(page)

  await signIn('customer', 'portal/NET')
  await page.getByRole('link', { name: new RegExp(title) }).click()
  await expect(page.getByRole('heading', { name: title })).toBeVisible()
  await expect(page.getByText('ルーターの近くに移動してください。')).toBeVisible()
})

test('customers search articles and agents paste one into a reply', async ({ page, signIn }) => {
  const summary = `VPN が切れる ${String(Date.now())}`
  await signIn('customer', 'portal/NET')
  await page.getByRole('searchbox', { name: '記事を検索' }).fill('ｖｐｎ')
  await expect(page.getByRole('link', { name: /VPN につながらないとき/ })).toBeVisible()
  await expect(page.getByRole('link', { name: /パスワードを忘れたとき/ })).toHaveCount(0)
  await page.getByRole('searchbox', { name: '記事を検索' }).fill('存在しない言葉')
  await expect(page.getByText('「存在しない言葉」に一致する記事はありません。')).toBeVisible()

  await page.getByRole('link', { name: /通信の障害/ }).click()
  await page.getByLabel('件名').fill(summary)
  await page.getByLabel('影響の大きさ').selectOption('自分だけ')
  await page.getByRole('button', { name: '送信' }).click()
  await expect(page).toHaveURL(/\/requests\/NET-\d+$/)
  const key = page.url().split('/').at(-1) ?? ''
  await signOut(page)

  await signIn('network.lead', `queue/${key}`)
  await openReplyTool(page, '記事を挿入')
  const finder = page.getByRole('region', { name: '記事を探す' })
  await finder.getByRole('searchbox', { name: '記事を検索' }).fill('VPN')
  await finder.getByRole('button', { name: '「VPN につながらないとき」を返信に貼る' }).click()
  await expect(page.getByRole('textbox', { name: '返信', exact: true })).toHaveValue(
    /VPN につながらないとき\nhttp.*\/portal\/NET\/articles\//,
  )
  await page.getByRole('button', { name: '返信する' }).click()
  await expect(page.getByRole('textbox', { name: '返信', exact: true })).toHaveValue('')
  await signOut(page)

  await signIn('customer', `requests/${key}`)
  await page.getByRole('link', { name: /\/portal\/NET\/articles\// }).click()
  await expect(page.getByRole('heading', { name: 'VPN につながらないとき' })).toBeVisible()
})

test('a customer solves their problem from a suggested article without sending', async ({
  page,
  signIn,
}) => {
  await signIn('customer', 'portal/NET')
  await page.getByRole('link', { name: /通信の障害/ }).click()
  await page.getByLabel('件名').fill('VPNにつながらない')
  const suggestions = page.getByRole('complementary', { name: 'この記事で解決するかもしれません' })
  await suggestions.getByRole('button', { name: 'VPN につながらないとき' }).click()
  await expect(suggestions.getByText('まず PC を再起動してください。')).toBeVisible()
  await suggestions.getByRole('button', { name: '解決しました' }).click()
  await expect(statusMessage(page)).toContainText('解決してよかったです')
  await page.getByRole('link', { name: 'ヘルプセンターに戻る' }).click()

  await page.getByRole('link', { name: /パスワードを忘れたとき/ }).click()
  await page.getByRole('button', { name: 'いいえ' }).click()
  await expect(statusMessage(page)).toHaveText('ご意見ありがとうございます。')
  await signOut(page)

  await signIn('network.lead', 'knowledge/NET')
  await expect(page.getByRole('button', { name: /VPN につながらないとき/ })).toContainText(
    /役に立った [1-9]/,
  )
  await expect(page.getByRole('button', { name: /パスワードを忘れたとき/ })).toContainText(
    /立たなかった [1-9]/,
  )
})

const orangePng = Buffer.from(
  'iVBORw0KGgoAAAANSUhEUgAAACAAAAASCAIAAAC1qksFAAAAH0lEQVR42mN4VqFBU8QwasGoBaMWjFowasGoBfSwAADLQG2u4s2R9QAAAABJRU5ErkJggg==',
  'base64',
)

function paddedPng(png: Buffer, bytes: number) {
  const type = Buffer.from('paDd')
  const data = Buffer.alloc(bytes)
  const length = Buffer.alloc(4)
  length.writeUInt32BE(bytes)
  const crc = Buffer.alloc(4)
  crc.writeUInt32BE(crc32(Buffer.concat([type, data])))
  const iend = png.length - 12
  return Buffer.concat([png.subarray(0, iend), length, type, data, crc, png.subarray(iend)])
}

test('articles show their thumbnail, or the default image without one', async ({
  page,
  signIn,
}) => {
  const title = `プリンターの紙詰まり ${String(Date.now())}`
  await signIn('network.lead', 'knowledge/NET')
  await page.getByRole('button', { name: /記事を追加/ }).click()
  await page.getByLabel('タイトル').fill(title)
  await page.getByLabel('本文').fill('トレイを開けて紙を取り除いてください。')
  const preview = page.getByTestId('thumbnail-preview')
  await expect(preview.locator('[data-default-thumbnail]')).toBeVisible()
  await page.getByLabel('画像を選ぶ').setInputFiles({
    name: 'notes.txt',
    mimeType: 'text/plain',
    buffer: Buffer.from('not an image'),
  })
  await expect(page.getByRole('alert')).toHaveText('PNG・JPEG・GIF・WebP の画像を選んでください。')
  await page.getByLabel('画像を選ぶ').setInputFiles({
    name: 'printer.png',
    mimeType: 'image/png',
    buffer: paddedPng(orangePng, 1_900_000),
  })
  await expect(preview.locator('img')).toHaveJSProperty('naturalWidth', 32)
  await page.getByRole('checkbox', { name: /ポータルに公開する/ }).check()
  await page.getByRole('button', { name: '記事を作成' }).click()
  await expect(page.getByRole('button', { name: new RegExp(title) })).toContainText('公開中')
  await expect(preview.locator('img')).toHaveAttribute('src', /\/thumbnail\?v=/)
  await signOut(page)

  await signIn('customer', 'portal/NET')
  const card = page.getByRole('link', { name: new RegExp(title) })
  await expect(card.locator('img')).toHaveJSProperty('naturalWidth', 32)
  await expect(
    page.getByRole('link', { name: /VPN につながらないとき/ }).locator('[data-default-thumbnail]'),
  ).toBeVisible()
  await card.click()
  await expect(page.getByRole('heading', { name: title })).toBeVisible()
  await expect(page.getByRole('article').locator('img')).toHaveJSProperty('naturalWidth', 32)
  await signOut(page)

  await signIn('network.lead', 'knowledge/NET')
  await page.getByRole('button', { name: new RegExp(title) }).click()
  await page.getByRole('button', { name: '標準の画像に戻す' }).click()
  await expect(preview.locator('[data-default-thumbnail]')).toBeVisible()
  await page.getByRole('button', { name: '保存' }).click()
  await expect(page.getByRole('button', { name: '保存' })).toBeDisabled()
  await expect(
    page.getByRole('button', { name: new RegExp(title) }).locator('[data-default-thumbnail]'),
  ).toBeVisible()
})

test('an article for named customers reaches only those customers', async ({ page, signIn }) => {
  const title = `本社の無線の設定 ${String(Date.now())}`
  await signIn('network.lead', 'knowledge/NET')
  await page.getByRole('button', { name: /記事を追加/ }).click()
  await page.getByLabel('タイトル').fill(title)
  await page.getByLabel('本文').fill('本社では専用の SSID を使ってください。')
  await page.getByRole('radio', { name: /指定した顧客/ }).check()
  await expect(page.getByText('顧客を 1 件以上選んでください。')).toBeVisible()
  await page.getByRole('checkbox', { name: 'サンプル商事 (企業全体)' }).check()
  await page.getByRole('checkbox', { name: /ポータルに公開する/ }).check()
  await page.getByRole('button', { name: '記事を作成' }).click()
  await expect(page.getByRole('button', { name: new RegExp(title) })).toContainText('指定した顧客')
  await signOut(page)

  await signIn('customer', 'portal/NET')
  await expect(page.getByRole('link', { name: new RegExp(title) })).toBeVisible()
  await expect(page.getByRole('link', { name: /回線が切れたときの一次切り分け/ })).toHaveCount(0)
  await signOut(page)

  await signIn('customer3', 'portal/NET')
  await expect(page.getByRole('link', { name: /VPN につながらないとき/ })).toBeVisible()
  await expect(page.getByRole('link', { name: new RegExp(title) })).toHaveCount(0)
})
