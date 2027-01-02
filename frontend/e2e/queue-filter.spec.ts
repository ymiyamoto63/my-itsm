import { expect, signOut, test } from './fixtures'

test.use({ viewport: { width: 1600, height: 900 } })

test('an agent narrows the queue and keeps the conditions as a shared view', async ({
  page,
  request,
  signIn,
}) => {
  const summary = `絞り込みの確認 ${String(Date.now())}`
  const raw = [
    `Message-ID: <${String(Date.now())}@filter.e2e.example>`,
    'From: customer@example.com',
    'To: net@support.my-itsm.example',
    `Subject: =?UTF-8?B?${Buffer.from(summary).toString('base64')}?=`,
    'Content-Type: text/plain; charset=UTF-8',
    '',
    'プリンター',
  ].join('\r\n')
  const mailed = await request.post('api/inbound-mail', {
    headers: { Authorization: 'Bearer dev-inbound-mail-token', 'Content-Type': 'message/rfc822' },
    data: raw,
  })
  expect(mailed.ok()).toBe(true)
  const viewName = `ネットワークの最高優先度 ${String(Date.now())}`

  await signIn('network.lead', 'queue?view=open')
  const row = page.getByRole('link', { name: summary })
  await expect(row).toBeVisible()

  const filters = page.getByRole('group', { name: '絞り込み' })
  await filters.getByRole('button', { name: /サービス/ }).click()
  await page.getByRole('checkbox', { name: 'ネットワーク' }).check()
  await page.keyboard.press('Escape')
  await expect(filters.getByRole('button', { name: /サービス: ネットワーク/ })).toBeVisible()
  await expect(row).toBeVisible()

  await filters.getByRole('button', { name: /優先度/ }).click()
  await page.getByRole('checkbox', { name: '最高' }).check()
  await page.keyboard.press('Escape')
  await expect(row).toHaveCount(0)

  await page.getByRole('button', { name: 'ビューとして保存' }).click()
  await page.getByLabel('ビューの名前').fill(viewName)
  await page.getByLabel('チームに共有する').check()
  await page.getByRole('button', { name: '保存', exact: true }).click()
  const saved = page.locator('[data-test="saved-filter"]', { hasText: viewName })
  await expect(saved).toHaveAttribute('aria-current', 'page')

  await page.reload()
  await expect(filters.getByRole('button', { name: /優先度: 最高/ })).toBeVisible()
  await expect(row).toHaveCount(0)

  await filters.getByRole('button', { name: /優先度/ }).click()
  await page.getByRole('checkbox', { name: '最高' }).uncheck()
  await page.keyboard.press('Escape')
  await expect(row).toBeVisible()
  await page.getByRole('button', { name: `「${viewName}」を上書き保存` }).click()
  await expect(page.getByRole('button', { name: 'このビューを削除' })).toBeVisible()

  await page.getByRole('button', { name: 'このビューを削除' }).click()
  await expect(saved).toHaveCount(0)
  await expect(page.getByRole('link', { name: '自分の担当' })).toHaveAttribute(
    'aria-current',
    'page',
  )
})

test('an agent finds a request by a word in its details and keeps the search as a view', async ({
  page,
  request,
  signIn,
}) => {
  const stamp = String(Date.now())
  const word = `型番XR${stamp}`
  const summary = `検索の確認 ${stamp}`
  const raw = [
    `Message-ID: <${stamp}@search.e2e.example>`,
    'From: customer@example.com',
    'To: net@support.my-itsm.example',
    `Subject: =?UTF-8?B?${Buffer.from(summary).toString('base64')}?=`,
    'Content-Type: text/plain; charset=UTF-8',
    '',
    `${word} のプリンターが動きません`,
  ].join('\r\n')
  const mailed = await request.post('api/inbound-mail', {
    headers: { Authorization: 'Bearer dev-inbound-mail-token', 'Content-Type': 'message/rfc822' },
    data: raw,
  })
  expect(mailed.ok()).toBe(true)

  await signIn('network.lead', 'queue?view=open')
  const rows = page.getByRole('table').locator('tbody tr')
  await expect(page.getByRole('link', { name: summary })).toBeVisible()

  const search = page.getByRole('searchbox', { name: '番号・件名・詳細・コメントを検索' })
  await search.fill(`  ｘｒ${stamp}  `)
  await expect(page).toHaveURL(new RegExp(`text=${encodeURIComponent(`ｘｒ${stamp}`)}($|&)`))
  await expect(page.getByRole('link', { name: summary })).toBeVisible()
  await expect(rows).toHaveCount(1)

  const viewName = `型番の検索 ${stamp}`
  await page.getByRole('button', { name: 'ビューとして保存' }).click()
  await page.getByLabel('ビューの名前').fill(viewName)
  await page.getByRole('button', { name: '保存', exact: true }).click()
  await expect(page.locator('[data-test="saved-filter"]', { hasText: viewName })).toHaveAttribute(
    'aria-current',
    'page',
  )
  await page.reload()
  await expect(search).toHaveValue(`ｘｒ${stamp}`)
  await expect(rows).toHaveCount(1)

  await page.getByRole('button', { name: 'このビューを削除' }).click()
  await expect(search).toHaveValue('')
})

test('an agent narrows the queue to new requests from one customer and sorts them', async ({
  page,
  request,
  signIn,
}) => {
  const stamp = String(Date.now())
  const summaries = [`並べ替え 1 ${stamp}`, `並べ替え 2 ${stamp}`]
  for (const [index, summary] of summaries.entries()) {
    const raw = [
      `Message-ID: <${stamp}.${String(index)}@sort.e2e.example>`,
      'From: customer2@example.com',
      'To: net@support.my-itsm.example',
      `Subject: =?UTF-8?B?${Buffer.from(summary).toString('base64')}?=`,
      'Content-Type: text/plain; charset=UTF-8',
      '',
      '並べ替えの確認',
    ].join('\r\n')
    const mailed = await request.post('api/inbound-mail', {
      headers: { Authorization: 'Bearer dev-inbound-mail-token', 'Content-Type': 'message/rfc822' },
      data: raw,
    })
    expect(mailed.ok()).toBe(true)
  }

  await signIn('network.lead', 'queue?view=open')
  const filters = page.getByRole('group', { name: '絞り込み' })
  await filters.getByRole('searchbox', { name: '報告者 (名前・メール・組織)' }).fill('二郎')
  await filters.getByRole('button', { name: /作成日/ }).click()
  await page.getByRole('checkbox', { name: '過去 1 日に作成' }).check()
  await page.keyboard.press('Escape')
  await expect(page).toHaveURL(/createdWithinDays=1/)
  const rows = page.getByRole('table').locator('tbody tr')
  await expect(rows.filter({ hasText: summaries[0] })).toHaveCount(1)
  await expect(rows.filter({ hasNotText: '顧客 二郎' })).toHaveCount(0)
  await expect(rows.first()).toContainText(summaries[1] ?? '')

  await filters.getByRole('combobox', { name: '並べ替え' }).selectOption('作成が古い順')
  await expect(page).toHaveURL(/order=OLDEST/)
  const ours = rows.filter({ hasText: stamp })
  await expect(ours.first()).toContainText(summaries[0] ?? '')
  await expect(ours.last()).toContainText(summaries[1] ?? '')

  await page.reload()
  await expect(filters.getByRole('combobox', { name: '並べ替え' })).toHaveValue('OLDEST')
  await expect(filters.getByRole('searchbox', { name: '報告者 (名前・メール・組織)' })).toHaveValue(
    '二郎',
  )
  await expect(filters.getByRole('button', { name: /作成日: 過去 1 日に作成/ })).toBeVisible()
})

test('an agent sees which customer company a request came from and narrows the queue to it', async ({
  page,
  request,
  signIn,
}) => {
  const stamp = String(Date.now())
  const summary = `会社の確認 ${stamp}`
  const raw = [
    `Message-ID: <${stamp}@company.e2e.example>`,
    'From: customer3@example.com',
    'To: net@support.my-itsm.example',
    `Subject: =?UTF-8?B?${Buffer.from(summary).toString('base64')}?=`,
    'Content-Type: text/plain; charset=UTF-8',
    '',
    '会社の確認',
  ].join('\r\n')
  const mailed = await request.post('api/inbound-mail', {
    headers: { Authorization: 'Bearer dev-inbound-mail-token', 'Content-Type': 'message/rfc822' },
    data: raw,
  })
  expect(mailed.ok()).toBe(true)

  await signIn('network.lead', 'queue?view=open')
  const filters = page.getByRole('group', { name: '絞り込み' })
  await filters.getByRole('button', { name: /報告者の組織/ }).click()
  await page.getByRole('checkbox', { name: 'サンプル工業' }).check()
  await page.keyboard.press('Escape')
  await expect(page).toHaveURL(/organization=/)
  const rows = page.getByRole('table').locator('tbody tr')
  const row = rows.filter({ hasText: summary })
  await expect(row.locator('[data-test="reporter-organizations"]')).toHaveText('サンプル工業')
  await expect(rows.filter({ hasNotText: 'サンプル工業' })).toHaveCount(0)

  await page.getByRole('combobox', { name: '並べ替え' }).selectOption('報告者の組織の名前順')
  await expect(page).toHaveURL(/order=ORGANIZATION/)

  await page.getByRole('link', { name: summary }).click()
  await expect(page.locator('[data-test="reporter-organizations"]')).toHaveText(
    '報告者の組織: サンプル工業',
  )
})

test('an agent narrows the queue by the plan that applied to the requests', async ({
  page,
  signIn,
}) => {
  const summary = `プランの確認 ${String(Date.now())}`
  await signIn('customer', 'portal/CLD')
  await page.getByRole('link', { name: /バックアップからの復元/ }).click()
  await page.getByLabel('件名').fill(summary)
  await page.getByRole('button', { name: '送信' }).click()
  await expect(page).toHaveURL(/\/requests\/CLD-\d+$/)
  await signOut(page)

  await signIn('cloud.regular', 'queue?view=open')
  const filters = page.getByRole('group', { name: '絞り込み' })
  const row = page.getByRole('link', { name: summary })
  await filters.getByRole('button', { name: /SLA のプラン/ }).click()
  await page.getByRole('checkbox', { name: 'クラウド基盤 の 標準' }).check()
  await page.keyboard.press('Escape')
  await expect(page).toHaveURL(/plan=/)
  await expect(row).toHaveCount(0)

  await filters.getByRole('button', { name: /SLA のプラン/ }).click()
  await page.getByRole('checkbox', { name: 'クラウド基盤 の プレミアム' }).check()
  await page.keyboard.press('Escape')
  await expect(row).toBeVisible()
})
