import { expect, test } from './fixtures'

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
    '月次レポート',
    '稼働状況',
    'マニュアル',
    '用語集',
  ])
})

test('the account menu and the notices sit at the top right', async ({ page, signIn }) => {
  await signIn('agent')

  await page.getByRole('button', { name: /^お知らせ/ }).click()
  await expect(page.getByRole('dialog')).toContainText('お知らせ')
  await page.keyboard.press('Escape')

  await page.getByRole('button', { name: 'ユーザーメニュー' }).click()
  await expect(page.getByRole('menu')).toContainText('agent@example.com')
  await expect(page.getByRole('menu')).toContainText('エージェント')
})

test('a phone opens the menu from the top bar', async ({ page, signIn }) => {
  await page.setViewportSize({ width: 390, height: 800 })
  await signIn('agent')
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
  await expect(page.getByRole('heading', { level: 3 })).toHaveText(['依頼の状況', '月次レポート'])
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

test('staff see where they are and search requests from the header', async ({ page, signIn }) => {
  await page.setViewportSize({ width: 1280, height: 800 })
  await signIn('admin', 'assets')
  await expect(page.getByRole('navigation', { name: '今いる場所' })).toHaveText(
    /変更と資産\s*\/\s*資産/,
  )

  await page.keyboard.press('/')
  await expect(page.getByRole('searchbox', { name: '依頼を検索' })).toBeFocused()
  await page.keyboard.type('NET-1')
  await page.keyboard.press('Enter')
  await expect(page).toHaveURL(/\/queue\?text=NET-1$/)
  await expect(page.getByRole('navigation', { name: '今いる場所' })).toHaveText(
    /サービスデスク\s*\/\s*キュー/,
  )
})

test('customers have no request search in the header', async ({ page, signIn }) => {
  await page.setViewportSize({ width: 1280, height: 800 })
  await signIn('customer')
  await expect(page.getByRole('searchbox', { name: '依頼を検索' })).toHaveCount(0)
})
