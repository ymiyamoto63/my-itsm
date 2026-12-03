import { expect, test as base, type Page } from '@playwright/test'

type Account = 'admin' | 'agent' | 'customer' | 'customer3'

export const test = base.extend<{ signIn: (account: Account, path?: string) => Promise<void> }>({
  page: async ({ page }, use) => {
    const problems: string[] = []
    page.on('console', (message) => {
      if (message.type() === 'error' || message.type() === 'warning') {
        problems.push(`console ${message.type()}: ${message.text()}`)
      }
    })
    page.on('pageerror', (error) => problems.push(`page error: ${error.message}`))
    page.on('response', (response) => {
      if (response.status() >= 400) {
        problems.push(
          `HTTP ${String(response.status())}: ${response.request().method()} ${response.url()}`,
        )
      }
    })
    await use(page)
    expect(problems, 'the browser reported errors or warnings').toEqual([])
  },
  signIn: async ({ page }, use) => {
    await use(async (account, path = '') => {
      await signIn(page, account, path)
    })
  },
})

async function signIn(page: Page, account: Account, path: string) {
  await page.goto(path)
  await page.getByLabel('メールアドレス').fill(`${account}@example.com`)
  await page.getByLabel('パスワード').fill('password')
  await page.getByRole('button', { name: 'ログイン' }).click()
  await expect(userMenu(page)).toBeVisible()
}

export function userMenu(page: Page) {
  return page.getByRole('button', { name: 'ユーザーメニュー' })
}

export async function openAccount(page: Page) {
  await userMenu(page).click()
  await page.getByRole('menuitem', { name: 'アカウント設定' }).click()
}

export async function signOut(page: Page) {
  await userMenu(page).click()
  await page.getByRole('menuitem', { name: 'ログアウト' }).click()
  await expect(page.getByRole('button', { name: 'ログイン' })).toBeVisible()
}

export { expect }

export function outsideTenants(path: string) {
  return new URL(path, `${process.env.E2E_BASE_URL ?? 'http://localhost:8080'}/`).href
}
