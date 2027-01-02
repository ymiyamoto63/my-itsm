import { expect, test as base, type Locator, type Page } from '@playwright/test'
import { recordCoverage } from './coverage'

type Account =
  | 'admin'
  | 'system.regular'
  | `${'network' | 'cloud' | 'security'}.${'lead' | 'regular' | 'contract'}`
  | 'customer'
  | 'customer2'
  | 'customer3'

export const test = base.extend<{
  signIn: (account: Account, path?: string) => Promise<void>
  coverage: undefined
}>({
  coverage: [
    async ({ browser, context }, use, testInfo) => {
      await recordCoverage(browser, context, testInfo.testId, () => use(undefined))
    },
    { auto: true },
  ],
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
    if (!page.isClosed()) {
      expect(
        await controlsWithoutPointer(page),
        'clickable controls must show the pointer cursor',
      ).toEqual([])
      expect(
        await shortLabelsBrokenOverLines(page),
        'short button labels must stay on one line',
      ).toEqual([])
    }
  },
  signIn: async ({ page }, use) => {
    await use(async (account, path = '') => {
      await signIn(page, account, path)
    })
  },
})

const clickableControls = [
  'a[href]',
  'button',
  'summary',
  'select',
  "input[type='checkbox']",
  "input[type='radio']",
  "input[type='file']:not(.sr-only)",
  "[role='button']",
  "[role='tab']",
  "[role='switch']",
  "[role='menuitem']",
  "[role='menuitemradio']",
  "[role='menuitemcheckbox']",
  "[role='option']",
].join(', ')

export function controlsWithoutPointer(page: Page) {
  return page.evaluate(
    (selector) =>
      [...document.querySelectorAll<HTMLElement>(selector)]
        .filter(
          (control) =>
            !control.matches(":disabled, [aria-disabled='true'], [data-disabled]") &&
            control.checkVisibility() &&
            getComputedStyle(control).cursor !== 'pointer',
        )
        .map(
          (control) =>
            `${control.tagName.toLowerCase()} "${(control.getAttribute('aria-label') ?? control.textContent).trim().slice(0, 40)}" (${getComputedStyle(control).cursor})`,
        ),
    clickableControls,
  )
}

function shortLabelsBrokenOverLines(page: Page) {
  return page.evaluate(() => {
    const linesOf = (text: Text) => {
      const range = document.createRange()
      range.selectNodeContents(text)
      return new Set(
        [...range.getClientRects()]
          .filter((rect) => rect.width > 0)
          .map((rect) => Math.round(rect.bottom)),
      ).size
    }
    return [...document.querySelectorAll<HTMLElement>("button, [role='button'], [role='tab']")]
      .filter((control) => {
        const label = control.innerText.trim()
        if (label === '' || label.length > 8 || !control.checkVisibility()) return false
        const walker = document.createTreeWalker(control, NodeFilter.SHOW_TEXT)
        for (let node = walker.nextNode(); node !== null; node = walker.nextNode()) {
          if (node instanceof Text && node.data.trim() !== '' && linesOf(node) > 1) return true
        }
        return false
      })
      .map((control) => control.innerText.trim())
  })
}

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

export async function confirmIn(page: Page, action: string) {
  await page.getByRole('alertdialog').getByRole('button', { name: action, exact: true }).click()
  await expect(page.getByRole('alertdialog')).toHaveCount(0)
}

export async function openSection(page: Page, name: string) {
  const region = page.getByRole('region', { name, exact: true })
  await expect(region).toBeVisible()
  const toggle = region.getByRole('button', { name, exact: true })
  if ((await toggle.count()) === 0) return
  if ((await toggle.getAttribute('aria-expanded')) === 'false') await toggle.click()
  await expect(toggle).toHaveAttribute('aria-expanded', 'true')
}

export async function choose(field: Locator, option: string) {
  await field.click()
  await field.page().getByRole('option', { name: option, exact: true }).click()
  await expect(field.page().getByRole('listbox')).toBeHidden()
  await expect(field).toContainText(option)
}

export async function openReplyTool(page: Page, name: 'テンプレート' | '記事を挿入') {
  const tool = page.getByRole('toolbar', { name: '返信に入れる' }).getByRole('button', { name })
  if ((await tool.getAttribute('aria-expanded')) === 'false') await tool.click()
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

export async function createService(
  page: Page,
  name: string,
  department = 'ネットワーク部',
): Promise<string> {
  const key = `S${String(Date.now() % 100_000_000)}`
  await page.goto('services')
  await page.getByRole('button', { name: 'サービスを追加' }).click()
  await page.getByLabel('名前').fill(name)
  await page.getByLabel('キー').fill(key)
  await page.getByLabel('主管部').selectOption(department)
  await page.getByRole('button', { name: '作成' }).click()
  await expect(page).toHaveURL(new RegExp(`/services/${key}\\?section=requestTypes$`))
  return key
}

export async function contractService(page: Page, service: string) {
  await page.goto('admin/organizations')
  await page.getByRole('button', { name: '顧客企業 サンプル商事', exact: true }).click()
  const contracts = page.getByRole('region', { name: '契約' })
  await contracts.getByRole('combobox', { name: 'サービス' }).selectOption(service)
  await contracts.getByLabel('開始日').fill('2026-01-01')
  await contracts.getByRole('button', { name: '契約を追加' }).click()
  await expect(contracts.getByRole('listitem').filter({ hasText: service })).toContainText(
    '2026-01-01 〜 期限なし',
  )
}

export { expect }

export function statusMessage(scope: Page | Locator) {
  return scope.getByRole('status').and(scope.locator(':not([data-test="loading-skeleton"])'))
}
