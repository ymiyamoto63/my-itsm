import { expect, signOut, test, openSection } from './fixtures'

test('an agent records an asset and ties it to a request about it', async ({ page, signIn }) => {
  const stamp = String(Date.now())
  const assetName = `PC-${stamp}`
  const summary = `画面が映らない ${stamp}`

  await signIn('network.lead', 'portal/NET')
  await page.getByRole('link', { name: /通信の障害/ }).click()
  await page.getByLabel('件名').fill(summary)
  await page.getByLabel('影響の大きさ').selectOption('自分だけ')
  await page.getByRole('button', { name: '送信' }).click()
  await expect(page).toHaveURL(/\/requests\/NET-\d+$/)
  const key = page.url().split('/').at(-1) ?? ''

  await page.getByRole('link', { name: '資産', exact: true }).click()
  await page.getByRole('button', { name: '資産を追加' }).click()
  const editor = page.getByRole('form', { name: '新しい資産' })
  await editor.getByLabel('種類').selectOption({ label: 'ノート PC' })
  await editor.getByLabel('名前').fill(assetName)
  await editor.getByLabel('顧客').selectOption({ label: 'サンプル商事 / サンプル商事' })
  await editor.getByLabel('利用者のメールアドレス').fill('customer@example.com')
  await editor.getByLabel('シリアル番号').fill(`SN-${stamp}`)
  await editor.getByRole('button', { name: '追加する' }).click()
  await expect(page).toHaveURL(/\/assets\/[0-9a-f-]+$/)
  await expect(page.getByRole('form', { name: assetName }).getByLabel('名前')).toHaveValue(
    assetName,
  )
  await expect(
    page.getByRole('form', { name: assetName }).getByLabel('顧客').locator('option:checked'),
  ).toHaveText('サンプル商事 / サンプル商事')

  await page.goto(`queue/${key}`)
  const card = page.getByRole('region', { name: '結び付いた資産' })
  await openSection(page, '結び付いた資産')
  await card.getByLabel('資産を探して結び付ける').fill(`SN-${stamp}`)
  await card.getByRole('button', { name: new RegExp(`${assetName} を結び付ける`) }).click()
  await card.getByRole('link', { name: new RegExp(assetName) }).click()

  const requests = page.getByRole('region', { name: '結び付いた依頼' })
  await expect(requests.getByRole('link', { name: new RegExp(summary) })).toBeVisible()
  await expect(requests.getByText(key)).toBeVisible()
})

test('an agent records what a server runs on and sees it from both sides', async ({
  page,
  signIn,
}) => {
  const name = `APP-${String(Date.now())}`
  await signIn('network.lead', 'assets')
  await page.getByRole('button', { name: '資産を追加' }).click()
  const editor = page.getByRole('form', { name: '新しい資産' })
  await editor.getByLabel('種類').selectOption({ label: 'サーバー' })
  await editor.getByLabel('名前').fill(name)
  await editor.getByRole('button', { name: '追加する' }).click()
  await expect(page).toHaveURL(/\/assets\/[0-9a-f-]+$/)

  const relations = page.getByRole('region', { name: '資産の関係' })
  await expect(relations.getByText('依存先はありません。')).toBeVisible()
  await relations.getByLabel('関係の種類').selectOption({ label: '上で動く' })
  await relations.getByLabel('依存先の資産を探す').fill('VM-HOST-01')
  await relations.getByRole('button', { name: /VM-HOST-01 を依存先にする/ }).click()
  const uses = relations.getByRole('group', { name: '依存先' })
  await expect(uses.getByText('上で動く')).toBeVisible()

  await uses.getByRole('link', { name: 'VM-HOST-01' }).click()
  const usedBy = page
    .getByRole('region', { name: '資産の関係' })
    .getByRole('group', { name: '依存元' })
  await expect(usedBy.getByRole('link', { name: 'STORAGE-01' })).toBeVisible()
  await expect(usedBy.getByRole('link', { name })).toBeVisible()
  await usedBy.getByRole('button', { name: `${name} との関係を外す` }).click()
  await expect(usedBy.getByRole('link', { name })).toHaveCount(0)
})

test('an agent records the servers a service rests on', async ({ page, signIn }) => {
  const name = `PORTAL-${String(Date.now())}`
  await signIn('cloud.regular', 'services/CLD?section=assets')
  const storage = page.getByRole('region', { name: '支える資産' })
  await expect(storage.getByRole('link', { name: /STORAGE-01/ })).toBeVisible()
  await signOut(page)

  await signIn('network.lead', 'assets')
  await page.getByRole('button', { name: '資産を追加' }).click()
  const editor = page.getByRole('form', { name: '新しい資産' })
  await editor.getByLabel('種類').selectOption({ label: 'サーバー' })
  await editor.getByLabel('名前').fill(name)
  await editor.getByRole('button', { name: '追加する' }).click()
  await expect(page).toHaveURL(/\/assets\/[0-9a-f-]+$/)
  await expect(
    page.getByRole('region', { name: '支えるサービス' }).getByText(/支えるサービスはありません/),
  ).toBeVisible()

  await page.goto('services/NET?section=assets')
  const portal = page.getByRole('region', { name: '支える資産' })
  await portal.getByLabel('資産を探して結び付ける').fill(name)
  await portal.getByRole('button', { name: new RegExp(`${name} を結び付ける`) }).click()
  await portal.getByRole('link', { name: new RegExp(name) }).click()

  const services = page.getByRole('region', { name: '支えるサービス' })
  await expect(services.getByRole('link', { name: 'ネットワーク' })).toBeVisible()
})

test('a failing server shows its impact and suggests the services a request affects', async ({
  page,
  request,
  signIn,
}) => {
  const stamp = String(Date.now())
  const summary = `仮想基盤が落ちた ${stamp}`
  const raw = [
    `Message-ID: <${stamp}@impact.e2e.example>`,
    'From: customer@example.com',
    'To: net@support.my-itsm.example',
    `Subject: =?UTF-8?B?${Buffer.from(summary).toString('base64')}?=`,
    'Content-Type: text/plain; charset=UTF-8',
    '',
    'サーバーにつながりません',
  ].join('\r\n')
  const mailed = await request.post('api/inbound-mail', {
    headers: { Authorization: 'Bearer dev-inbound-mail-token', 'Content-Type': 'message/rfc822' },
    data: raw,
  })
  expect(mailed.ok()).toBe(true)

  await signIn('network.lead', 'assets')
  await page.getByLabel('資産を検索').fill('VM-HOST-01')
  await page
    .getByRole('navigation', { name: '資産の一覧' })
    .getByRole('button', { name: /VM-HOST-01/ })
    .click()
  const impact = page.getByRole('region', { name: '影響範囲' })
  const services = impact.getByRole('group', { name: '影響を受けるサービス' })
  await expect(services.getByRole('listitem').filter({ hasText: 'クラウド基盤' })).toBeVisible()
  await expect(services.getByRole('listitem').filter({ hasText: 'ネットワーク' })).toBeVisible()
  await expect(
    impact
      .getByRole('group', { name: '影響を受ける資産' })
      .getByRole('link', { name: /STORAGE-01/ }),
  ).toBeVisible()

  await page.goto('queue?view=open')
  await page.getByRole('link', { name: summary }).click()
  const assets = page.getByRole('region', { name: '結び付いた資産' })
  await openSection(page, '結び付いた資産')
  await assets.getByLabel('資産を探して結び付ける').fill('VM-HOST-01')
  await assets.getByRole('button', { name: /VM-HOST-01 を結び付ける/ }).click()
  const affected = page.getByRole('region', { name: '影響するサービス' })
  await openSection(page, '影響するサービス')
  await affected.getByRole('button', { name: '+ クラウド基盤 を付ける' }).click()
  await expect(affected.getByRole('button', { name: 'クラウド基盤 を外す' })).toBeVisible()
  await expect(affected.getByRole('button', { name: '+ クラウド基盤 を付ける' })).toHaveCount(0)
  await expect(affected.getByRole('button', { name: '+ ネットワーク を付ける' })).toBeVisible()
})

test('a customer sees the assets of their company and picks one in a request', async ({
  page,
  signIn,
}) => {
  const summary = `ファイアウォールが落ちた ${String(Date.now())}`
  await signIn('customer', 'my-assets')
  const office = page.getByRole('region', { name: 'サンプル商事', exact: true })
  await expect(office.getByText('FW-01')).toBeVisible()
  await expect(office.getByText('UTM-200')).toBeVisible()
  await expect(
    page.getByRole('region', { name: 'サンプル商事 (企業全体)' }).getByText('ウイルス対策ソフト'),
  ).toBeVisible()
  await expect(page.getByText('UTM-100')).toHaveCount(0)

  await page.goto('portal/NET')
  await page.getByRole('link', { name: /通信の障害/ }).click()
  await page.getByLabel('件名').fill(summary)
  await page.getByLabel('影響の大きさ').selectOption('自分だけ')
  await page.getByRole('group', { name: '関係する資産' }).getByLabel(/FW-01/).check()
  await page.getByRole('button', { name: '送信' }).click()
  await expect(page).toHaveURL(/\/requests\/NET-\d+$/)
  await expect(page.getByRole('region', { name: '関係する資産' }).getByText('FW-01')).toBeVisible()
})

test('staff tell same-named assets apart by their customers', async ({ page, signIn }) => {
  await signIn('admin', 'assets')
  await page.getByRole('searchbox', { name: '資産を検索' }).fill('FW-01')
  const list = page.getByRole('navigation', { name: '資産の一覧' })
  for (const customer of ['サンプル工業', 'サンプル商事', 'サンプル商事 大阪支店']) {
    await expect(
      list
        .getByRole('region', { name: customer, exact: true })
        .getByRole('button', { name: /FW-01/ }),
    ).toBeVisible()
  }
})
