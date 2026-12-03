import { type Page } from '@playwright/test'
import { expect, test, userMenu } from './fixtures'

async function submit(page: Page): Promise<string> {
  await page.goto('portal/IT')
  await page.getByRole('link', { name: /PC・ソフトウェアのトラブル/ }).click()
  await page.getByLabel('要約').fill(`テナントの確認 ${String(Date.now())}`)
  await page.getByLabel('影響の大きさ').selectOption('自分だけ')
  await page.getByRole('button', { name: '送信' }).click()
  await expect(page).toHaveURL(/\/requests\/IT-\d+$/)
  return page.url().split('/').at(-1) ?? ''
}

test('a sign-in at one service desk does not reach another', async ({ page, signIn }) => {
  await signIn('customer', 'requests')
  const key = await submit(page)

  await page.goto(`../beta/requests/${key}`)
  await expect(page.getByRole('button', { name: 'ログイン' })).toBeVisible()
  await expect(userMenu(page)).toBeHidden()
})

test('an admin of another service desk sees none of its requests', async ({
  page,
  signIn,
  browser,
  baseURL,
}) => {
  await signIn('customer', 'requests')
  const key = await submit(page)

  const context = await browser.newContext({ baseURL: new URL('../beta/', baseURL).href })
  const beta = await context.newPage()
  await beta.goto(`queue/${key}`)
  await beta.getByLabel('メールアドレス').fill('admin@example.com')
  await beta.getByLabel('パスワード').fill('password')
  await beta.getByRole('button', { name: 'ログイン' }).click()

  await expect(userMenu(beta)).toBeVisible()
  await expect(beta.getByText('この依頼は見つかりませんでした。')).toBeVisible()
  await userMenu(beta).click()
  await expect(
    beta.getByRole('menu', { name: 'ユーザーメニュー' }).getByText('ベータ 管理者'),
  ).toBeVisible()
  await expect(beta).toHaveURL(new RegExp(`/t/beta/queue/${key}$`))
})
