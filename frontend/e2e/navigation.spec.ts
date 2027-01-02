import { expect, test } from './fixtures'
import { requirement } from './requirement'

test('staff move around with the grouped sidebar and can fold it down to icons', async ({
  page,
  signIn,
}) => {
  await signIn('admin')
  const menu = page.getByRole('navigation', { name: 'メインメニュー' })
  await expect(menu.getByRole('group', { name: 'サービスデスク' })).toBeVisible()
  await expect(menu.getByRole('group', { name: '管理' })).toBeVisible()

  await menu.getByRole('link', { name: 'キュー', exact: true }).click()
  await expect(menu.getByRole('link', { name: 'キュー', exact: true })).toHaveAttribute(
    'aria-current',
    'page',
  )

  await page.getByRole('button', { name: 'メニューを折りたたむ' }).click()
  await expect(menu.getByText('サービスデスク', { exact: true })).toHaveCount(0)
  await page.reload()
  await menu.getByRole('link', { name: '資産', exact: true }).click()
  await expect(page).toHaveURL(/\/assets$/)
  await page.getByRole('button', { name: 'メニューを広げる' }).click()
  await expect(menu.getByText('サービスデスク', { exact: true })).toBeVisible()
})

test('customers see a short menu', async ({ page, signIn }) => {
  await signIn('customer')
  const menu = page.getByRole('navigation', { name: 'メインメニュー' })

  await expect(menu.getByRole('link')).toHaveText([
    'ヘルプセンター',
    '依頼の状況',
    '契約',
    '資産',
    '月次の実績',
    '稼働状況',
    'マニュアル',
    '用語集',
  ])
})

test('the account menu and the notices sit at the top right', async ({ page, signIn }) => {
  await signIn('network.lead')

  await page.getByRole('button', { name: /^お知らせ/ }).click()
  await expect(page.getByRole('dialog')).toContainText('お知らせ')
  await page.keyboard.press('Escape')

  await page.getByRole('button', { name: 'ユーザーメニュー' }).click()
  await expect(page.getByRole('menu')).toContainText('network.lead@example.com')
  await expect(page.getByRole('menu')).toContainText('エージェント')
})

test('a phone opens the menu from the top bar', async ({ page, signIn }) => {
  await page.setViewportSize({ width: 390, height: 800 })
  await signIn('network.lead')
  await expect(page.getByRole('navigation', { name: 'メインメニュー' })).toHaveCount(0)

  await page.getByRole('button', { name: 'メニューを開く' }).click()
  await page.getByRole('link', { name: '当番' }).click()

  await expect(page).toHaveURL(/\/on-call$/)
  await expect(page.getByRole('dialog')).toHaveCount(0)
})

test('the manual explains only the menu items the reader can use', async ({ page, signIn }) => {
  await signIn('customer')
  await page
    .getByRole('navigation', { name: 'メインメニュー' })
    .getByRole('link', { name: 'マニュアル' })
    .click()

  await expect(page.getByRole('heading', { name: 'マニュアル', level: 1 })).toBeVisible()
  await expect(page.getByRole('heading', { name: '依頼の状況', level: 3 })).toBeVisible()
  await expect(page.getByRole('heading', { name: 'キュー', level: 3 })).toHaveCount(0)

  await page.getByRole('searchbox', { name: 'マニュアルを検索' }).fill('満足度')
  await expect(page.getByRole('heading', { level: 3 })).toHaveText(['依頼の状況', '月次の実績'])
  await page
    .getByRole('article', { name: '依頼の状況' })
    .getByRole('link', { name: /この画面を開く/ })
    .click()
  await expect(page).toHaveURL(/\/requests$/)
})

test('staff read the manual for the admin pages too', async ({ page, signIn }) => {
  await signIn('admin', 'manual')

  await expect(page.getByRole('heading', { name: 'キュー', level: 3 })).toBeVisible()
  await expect(page.getByRole('heading', { name: '監査ログ', level: 3 })).toBeVisible()
})

test('the glossary explains the words by business domain', async ({ page, signIn }) => {
  await signIn('customer')
  await page
    .getByRole('navigation', { name: 'メインメニュー' })
    .getByRole('link', { name: '用語集' })
    .click()

  await expect(page.getByRole('heading', { name: '用語集', level: 1 })).toBeVisible()
  await expect(page.getByRole('heading', { name: 'インシデント・問題・変更 (ITSM)' })).toBeVisible()

  await page.getByRole('searchbox', { name: '用語を検索' }).fill('CSAT')
  await expect(page.getByRole('term')).toHaveText([/満足度/])
  await expect(page.getByRole('definition')).toContainText(['5 段階'])
})

test(
  'staff see where they are and search requests from the one search box in the header',
  requirement(
    'R65-5-1',
    '上の検索の入口は 1 つで、/ キーか Ctrl+K で開き、画面への移動と依頼の検索 (スタッフだけ) を同じ欄で行う',
  ),
  async ({ page, signIn }) => {
    await page.setViewportSize({ width: 1280, height: 800 })
    await signIn('admin', 'assets')
    await expect(page.getByRole('navigation', { name: '今いる場所' })).toHaveText(
      /変更と資産\s*\/\s*資産/,
    )
    await expect(page.getByRole('banner').getByRole('searchbox')).toHaveCount(0)

    await page.keyboard.press('/')
    const search = page.getByRole('combobox', { name: '画面や依頼へ移動' })
    await expect(search).toBeFocused()
    await page.keyboard.type('プリンター')
    await expect(page.getByRole('option').first()).toHaveText('キューで「プリンター」を探す')
    await page.keyboard.press('Enter')
    await expect(page).toHaveURL(/\/queue\?view=custom&text=%E3%83%97/)
    await expect(
      page.getByRole('searchbox', { name: '番号・件名・詳細・コメントを検索' }),
    ).toHaveValue('プリンター')
    await expect(page.getByRole('navigation', { name: '今いる場所' })).toHaveText(
      /サービスデスク\s*\/\s*キュー/,
    )
  },
)

test('customers open the same search box but find no queue', async ({ page, signIn }) => {
  await page.setViewportSize({ width: 1280, height: 800 })
  await signIn('customer')
  await page.getByRole('button', { name: '検索', exact: true }).click()
  const search = page.getByRole('combobox', { name: '画面や依頼へ移動' })
  await search.fill('プリンター')
  await expect(page.getByRole('option')).toHaveCount(0)
})

test('staff jump to a page or a request from the move dialog and fold a menu group', async ({
  page,
  signIn,
}) => {
  await signIn('network.lead')
  const menu = page.getByRole('navigation', { name: 'メインメニュー' })
  await expect(menu.getByRole('link', { name: '依頼の状況' })).toHaveCount(0)

  await page.keyboard.press('Control+k')
  const search = page.getByRole('combobox', { name: '画面や依頼へ移動' })
  await search.fill('当番')
  await search.press('Enter')
  await expect(page).toHaveURL(/\/on-call$/)

  await page.getByRole('button', { name: '検索', exact: true }).click()
  await search.fill('依頼の状況')
  await page.getByRole('option', { name: '依頼の状況 自分の作業' }).click()
  await expect(page).toHaveURL(/\/requests$/)

  await page.keyboard.press('Control+k')
  await search.fill('net-999999')
  await expect(page.getByRole('option').first()).toHaveText('依頼 NET-999999 を開く')
  await search.press('Escape')

  const knowledge = menu.getByRole('button', { name: 'ナレッジ', exact: true })
  await knowledge.click()
  await expect(knowledge).toHaveAttribute('aria-expanded', 'false')
  await expect(menu.getByRole('link', { name: '返信のテンプレート' })).toHaveCount(0)
  await page.reload()
  await expect(menu.getByRole('link', { name: '返信のテンプレート' })).toHaveCount(0)
  await knowledge.click()
  await expect(menu.getByRole('link', { name: '返信のテンプレート' })).toBeVisible()
})

test(
  'the menus of figures are named apart from the reports handed out as files',
  requirement(
    'R64-4-1',
    '依頼の集計のメニューは「依頼の統計」「顧客ごとの実績」「月次の実績」と呼び、配布ファイルの種別のレポートと名前が重ならない',
  ),
  async ({ page, signIn }) => {
    await signIn('admin')
    const menu = page.getByRole('navigation', { name: 'メインメニュー' })
    await menu.getByRole('link', { name: '依頼の統計', exact: true }).click()
    await expect(page.getByRole('heading', { name: '依頼の統計', level: 1 })).toBeVisible()
    await menu.getByRole('link', { name: '顧客ごとの実績', exact: true }).click()
    await expect(page.getByRole('heading', { name: '顧客ごとの実績', level: 1 })).toBeVisible()
    await expect(menu.getByRole('link', { name: /レポート/ })).toHaveCount(0)
  },
)
