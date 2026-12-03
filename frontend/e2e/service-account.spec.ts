import { type Browser, type Page } from '@playwright/test'
import { expect, test, userMenu } from './fixtures'

async function signInAs(
  browser: Browser,
  baseURL: string | undefined,
  email: string,
  path: string,
) {
  const context = await browser.newContext({ baseURL })
  const page = await context.newPage()
  await page.goto(path)
  await page.getByLabel('メールアドレス').fill(email)
  await page.getByLabel('パスワード').fill('password')
  await page.getByRole('button', { name: 'ログイン' }).click()
  await expect(userMenu(page)).toBeVisible()
  return page
}

async function submit(page: Page, summary: string): Promise<string> {
  await page.goto('portal/IT')
  await page.getByRole('link', { name: /PC・ソフトウェアのトラブル/ }).click()
  await page.getByLabel('要約').fill(summary)
  await page.getByLabel('影響の大きさ').selectOption('自分だけ')
  await page.getByRole('button', { name: '送信' }).click()
  await expect(page).toHaveURL(/\/requests\/IT-\d+$/)
  return page.url().split('/').at(-1) ?? ''
}

test('a request made in one service account is seen only by its members', async ({
  page,
  signIn,
  browser,
  baseURL,
}) => {
  await signIn('customer3', 'requests')
  await expect(page.getByRole('combobox', { name: '表示するサービスアカウント' })).toBeHidden()
  const key = await submit(page, `大阪の依頼 ${String(Date.now())}`)

  const customer = await signInAs(browser, baseURL, 'customer@example.com', `requests/${key}`)
  await expect(customer.getByText('この依頼は見つかりませんでした。')).toBeVisible()

  const agent = await signInAs(browser, baseURL, 'agent@example.com', `queue/${key}`)
  await expect(agent.getByRole('heading', { name: /大阪の依頼/ })).toBeVisible()
  const switcher = agent.getByRole('combobox', { name: '表示するサービスアカウント' })
  await switcher.selectOption('既定')
  await expect(agent.getByText('この依頼は見つかりませんでした。')).toBeVisible()
  await switcher.selectOption('大阪')
  await expect(agent.getByRole('heading', { name: /大阪の依頼/ })).toBeVisible()
  await switcher.selectOption('所属するすべて')
  await expect(agent.getByRole('heading', { name: /大阪の依頼/ })).toBeVisible()
})

test('an admin adds a service account for a site and its members', async ({ page, signIn }) => {
  const site = `名古屋 ${String(Date.now())}`
  const name = `${site} 窓口`
  await signIn('admin', 'admin/service-accounts')
  await page.getByRole('textbox', { name: '拠点名' }).fill(site)
  await page.getByRole('button', { name: '追加' }).first().click()
  await expect(page.getByRole('listitem').getByText(site, { exact: true })).toBeVisible()

  await page.getByRole('button', { name: '新しいサービスアカウント' }).click()
  await page.getByLabel('名前', { exact: true }).fill(name)
  await page.getByLabel('拠点', { exact: true }).selectOption(site)
  await page.getByRole('button', { name: 'サービスアカウントを追加' }).click()
  await expect(page.getByRole('button', { name: new RegExp(`^${name}`) })).toHaveAttribute(
    'aria-current',
    'true',
  )

  await page
    .getByRole('textbox', { name: 'ユーザーのメールアドレス' })
    .fill('customer2@example.com')
  await page.getByRole('button', { name: 'メンバーを追加' }).click()
  await expect(page.getByText('顧客 二郎')).toBeVisible()
})
