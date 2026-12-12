import AxeBuilder from '@axe-core/playwright'
import { type APIRequestContext, type Locator, type Page } from '@playwright/test'
import { expect, statusMessage, test, userMenu } from './fixtures'

function wrappedLabels(items: Locator) {
  return items.evaluateAll((elements) =>
    elements
      .filter((item) => {
        const lineHeight = Number.parseFloat(getComputedStyle(item).lineHeight)
        const padding =
          Number.parseFloat(getComputedStyle(item).paddingTop) +
          Number.parseFloat(getComputedStyle(item).paddingBottom)
        return item.getBoundingClientRect().height - padding > lineHeight * 1.5
      })
      .map((item) => item.textContent.trim()),
  )
}

function pageOverflow(page: Page) {
  return page.evaluate(
    () => document.documentElement.scrollWidth - document.documentElement.clientWidth,
  )
}

for (const width of [390, 768, 1024, 1280]) {
  test(`the admin header fits a ${String(width)}px screen without breaking its labels`, async ({
    page,
    signIn,
  }) => {
    await page.setViewportSize({ width, height: 800 })
    await signIn('admin', 'admin/audit-log')
    await expect(page.getByRole('heading', { name: '監査ログ' })).toBeVisible()

    expect(await pageOverflow(page)).toBe(0)
    const wrapped = await wrappedLabels(page.getByRole('banner').locator('a, button'))
    expect(wrapped).toEqual([])
  })

  test(`the service settings tabs fit a ${String(width)}px screen without breaking their labels`, async ({
    page,
    signIn,
  }) => {
    await page.setViewportSize({ width, height: 800 })
    await signIn('admin', 'services/NET?section=webhooks')
    const tabs = page.getByRole('navigation', { name: 'サービスの設定' })
    await expect(tabs.getByRole('link', { name: 'Webhook' })).toBeVisible()

    expect(await pageOverflow(page)).toBe(0)
    expect(await wrappedLabels(tabs.getByRole('link'))).toEqual([])
  })
}

function horizontalScroll(element: Locator) {
  return element.evaluate((box) => box.scrollWidth - box.clientWidth)
}

for (const width of [1280, 1440, 1536, 1920, 2200]) {
  test(`the queue table shows every column on a ${String(width)}px screen`, async ({
    page,
    request,
    signIn,
  }) => {
    const summary = `拠点のネットワークにつながらず業務が止まっている件の調査 ${String(Date.now())}`
    const mailed = await request.post('api/inbound-mail', {
      headers: { Authorization: 'Bearer dev-inbound-mail-token', 'Content-Type': 'message/rfc822' },
      data: [
        `Message-ID: <${String(Date.now())}-${String(width)}@queue-width.e2e.example>`,
        'From: customer@example.com',
        'To: net@support.my-itsm.example',
        `Subject: =?UTF-8?B?${Buffer.from(summary).toString('base64')}?=`,
        'Content-Type: text/plain; charset=UTF-8',
        '',
        'queue width',
      ].join('\r\n'),
    })
    expect(mailed.ok()).toBe(true)
    await page.setViewportSize({ width, height: 900 })
    await signIn('admin', 'queue?view=open')
    const table = page.getByRole('table')
    await expect(table.getByRole('link', { name: summary })).toBeVisible()

    expect(await horizontalScroll(table.locator('xpath=..'))).toBe(0)
    expect(await pageOverflow(page)).toBe(0)
  })
}

function wrappedCardTitles(page: Page) {
  return page.evaluate(() =>
    [
      ...document.querySelectorAll(
        'main .grid > * > p.text-xs:first-child, main .grid > * > a > span.text-xs:first-child',
      ),
    ]
      .filter(
        (title) =>
          title.getBoundingClientRect().height >
          Number.parseFloat(getComputedStyle(title).lineHeight) * 1.5,
      )
      .map((title) => title.textContent.trim()),
  )
}

for (const width of [1024, 1280, 1440, 1920, 2200]) {
  test(`the summary cards keep their titles on one line on a ${String(width)}px screen`, async ({
    page,
    signIn,
  }) => {
    await page.setViewportSize({ width, height: 900 })
    await signIn('admin', 'work')
    await expect(page.getByRole('link', { name: /対応中の重大インシデント/ })).toBeVisible()
    expect(await wrappedCardTitles(page)).toEqual([])

    await page.goto('reports')
    await expect(page.getByRole('group', { name: /MTTA/ })).toBeVisible()
    expect(await wrappedCardTitles(page)).toEqual([])
  })
}

const pages = [
  '/',
  '/portal/NET',
  '/requests',
  '/approvals',
  '/contracts',
  '/my-assets',
  '/status',
  '/account',
  '/oauth/authorize',
  '/work',
  '/queue',
  '/tasks',
  '/changes',
  '/reports',
  '/customer-reports',
  '/my-report',
  '/work-report',
  '/assets',
  '/services',
  '/major-incidents',
  '/known-errors',
  '/raise-request',
  '/knowledge',
  '/reply-templates',
  '/service-files',
  '/on-call',
  '/alerts',
  '/services/NET',
  '/admin/users',
  '/admin/branding',
  '/departments',
  '/admin/organizations',
  '/customer-invitations',
  '/admin/audit-log',
  '/admin/retention',
  '/admin/vendors',
  '/admin/announcements',
  '/manual',
  '/glossary',
  '/functional-spec',
]

function stickyWithContentBelow(page: Page) {
  return page.evaluate(() =>
    [...document.querySelectorAll('main *')]
      .filter(
        (element) =>
          getComputedStyle(element).position === 'sticky' && element.nextElementSibling !== null,
      )
      .map((element) => element.outerHTML.slice(0, 80)),
  )
}

async function pagesWithArguments(page: Page, request: APIRequestContext) {
  const stamp = String(Date.now())
  const mailed = await request.post('api/inbound-mail', {
    headers: { Authorization: 'Bearer dev-inbound-mail-token', 'Content-Type': 'message/rfc822' },
    data: [
      `Message-ID: <${stamp}@layout.e2e.example>`,
      'From: customer@example.com',
      'To: net@support.my-itsm.example',
      `Subject: layout ${stamp}`,
      '',
      'layout',
    ].join('\r\n'),
  })
  expect(mailed.ok()).toBe(true)
  const found = (await (await page.request.get(`api/queue?text=${stamp}`)).json()) as {
    key: string
  }[]
  const portalForm = await page.request.get('api/services/NET/request-types')
  const requestTypes = (await portalForm.json()) as { id: string }[]
  const requestPages = found.map((each) => `/queue/${each.key}`)
  const formPages = requestTypes.slice(0, 1).map((type) => `/portal/NET/${type.id}`)
  const departments = (await (await page.request.get('api/departments')).json()) as {
    id: string
  }[]
  const documentPages = departments.slice(0, 1).map((each) => `/departments/${each.id}/documents`)
  const firstIds = async (path: string) =>
    ((await (await page.request.get(path)).json()) as { id: string }[])
      .slice(0, 1)
      .map((each) => each.id)
  const assetPages = (await firstIds('api/assets')).map((id) => `/assets/${id}`)
  const alertPages = (await firstIds('api/services/NET/alerts')).map((id) => `/alerts/${id}`)
  const articlePages = (await firstIds('api/services/NET/articles')).map(
    (id) => `/portal/NET/articles/${id}`,
  )
  const customerRequestPages = found.map((each) => `/requests/${each.key}`)
  const opened = [
    ...requestPages,
    ...customerRequestPages,
    ...formPages,
    ...documentPages,
    ...assetPages,
    ...alertPages,
    ...articlePages,
  ]
  expect(opened).toHaveLength(7)
  return opened
}

async function coveringOn(page: Page, paths: string[]) {
  await page.setViewportSize({ width: 1280, height: 720 })
  const covering: string[] = []
  for (const path of paths) {
    await page.goto(path.slice(1))
    await page.waitForLoadState('networkidle')
    for (const element of await stickyWithContentBelow(page)) covering.push(`${path}: ${element}`)
  }
  return covering
}

for (const path of pages) {
  test(`nothing sticks over the content that follows it on ${path} on a wide screen`, async ({
    page,
    signIn,
  }) => {
    await signIn('admin', '')
    expect(await coveringOn(page, [path])).toEqual([])
  })
}

test('nothing sticks over the content that follows it on a request and a request form on a wide screen', async ({
  page,
  request,
  signIn,
}) => {
  await signIn('admin', '')
  expect(await coveringOn(page, await pagesWithArguments(page, request))).toEqual([])
})

const serviceSettingSections = [
  'offering',
  'contracts',
  'assets',
  'requestTypes',
  'workflow',
  'staffFields',
  'sla',
  'portal',
  'email',
  'webhooks',
  'notices',
  'automation',
]

function misalignedFieldRows(page: Page) {
  return page.evaluate(() => {
    const control =
      'input:not([type=checkbox]):not([type=radio]):not([type=hidden]):not([type=file]), select, button'
    const visible = (element: Element) => {
      const box = element.getBoundingClientRect()
      return box.width > 0 && box.height > 0
    }
    const isField = (cell: Element) =>
      cell.querySelector('label') !== null && cell.querySelector(control) !== null
    const controlOf = (cell: Element) =>
      cell.matches(control) ? cell : [...cell.querySelectorAll(control)].find(visible)
    const overlaps = (a: DOMRect, b: DOMRect) => a.top < b.bottom && b.top < a.bottom
    const problems: string[] = []
    for (const container of document.querySelectorAll('main form, main form *')) {
      const display = getComputedStyle(container).display
      const isRow =
        display.endsWith('grid') ||
        (display.endsWith('flex') && getComputedStyle(container).flexDirection === 'row')
      if (!isRow) continue
      const cells = [...container.children].filter(visible)
      if (!cells.some(isField)) continue
      const rows: Element[][] = []
      for (const cell of cells) {
        const box = cell.getBoundingClientRect()
        const row = rows.find((each) =>
          each.some((other) => overlaps(other.getBoundingClientRect(), box)),
        )
        if (row) row.push(cell)
        else rows.push([cell])
      }
      for (const row of rows) {
        const controls = row
          .filter((cell) => isField(cell) || cell.matches('button'))
          .map(controlOf)
          .filter((each) => each !== undefined)
        if (controls.length < 2) continue
        const bottoms = controls.map((each) => each.getBoundingClientRect().bottom)
        if (Math.max(...bottoms) - Math.min(...bottoms) > 2)
          problems.push(controls.map((each) => each.outerHTML.slice(0, 80)).join(' | '))
      }
    }
    return problems
  })
}

const serviceSections = serviceSettingSections.map((section) => `/services/NET?section=${section}`)

for (const path of new Set([...pages, ...serviceSections])) {
  test(`the fields of a form row on ${path} line up their inputs and buttons`, async ({
    page,
    signIn,
  }) => {
    await page.setViewportSize({ width: 1440, height: 900 })
    await signIn('admin', path.slice(1))
    await page.waitForLoadState('networkidle')
    expect(await misalignedFieldRows(page)).toEqual([])
  })
}

test('the fields of a form row on a request and a request form line up their inputs and buttons', async ({
  page,
  request,
  signIn,
}) => {
  await page.setViewportSize({ width: 1440, height: 900 })
  await signIn('admin', '')
  const misaligned: string[] = []
  for (const path of await pagesWithArguments(page, request)) {
    await page.goto(path.slice(1))
    await page.waitForLoadState('networkidle')
    for (const row of await misalignedFieldRows(page)) misaligned.push(`${path}: ${row}`)
  }
  expect(misaligned).toEqual([])
})

const wcag = ['wcag2a', 'wcag2aa', 'wcag21a', 'wcag21aa', 'wcag22aa']

async function accessibilityViolations(page: Page, path: string) {
  await page.waitForFunction(() =>
    document.getAnimations().every((animation) => animation.playState !== 'running'),
  )
  const results = await new AxeBuilder({ page }).withTags(wcag).analyze()
  return results.violations.flatMap((violation) =>
    violation.nodes.map((node) => `${path}: ${violation.id} ${node.target.join(' ')}`),
  )
}

for (const colorScheme of ['light', 'dark'] as const) {
  test.describe(`in the ${colorScheme} theme`, () => {
    test.beforeEach(async ({ page }) => {
      await page.emulateMedia({ colorScheme })
    })

    test('the sign-in page follows the accessibility rules of WCAG 2.2 AA', async ({ page }) => {
      await page.goto('')
      await expect(page.getByRole('button', { name: 'ログイン' })).toBeVisible()
      expect(await accessibilityViolations(page, '/signin')).toEqual([])
    })

    for (const path of new Set(pages)) {
      test(`${path} follows the accessibility rules of WCAG 2.2 AA`, async ({ page, signIn }) => {
        await signIn('admin', path.slice(1))
        await page.waitForLoadState('networkidle')
        expect(await accessibilityViolations(page, path)).toEqual([])
      })
    }

    test('a request and a request form follow the accessibility rules of WCAG 2.2 AA', async ({
      page,
      request,
      signIn,
    }) => {
      await signIn('admin', '')
      const violations: string[] = []
      for (const path of await pagesWithArguments(page, request)) {
        await page.goto(path.slice(1))
        await page.waitForLoadState('networkidle')
        violations.push(...(await accessibilityViolations(page, path)))
      }
      expect(violations).toEqual([])
    })

    test('opened menus and choices follow the accessibility rules of WCAG 2.2 AA', async ({
      page,
      request,
      signIn,
    }) => {
      await signIn('admin', '')
      const [requestPage] = await pagesWithArguments(page, request)
      await page.goto(requestPage.slice(1))
      const violations: string[] = []
      await page.getByLabel('優先度', { exact: true }).click()
      await expect(page.getByRole('listbox')).toBeVisible()
      violations.push(...(await accessibilityViolations(page, `${requestPage} 優先度`)))
      await page.keyboard.press('Escape')
      await expect(page.getByRole('listbox')).toBeHidden()
      await expect(page.getByRole('button', { name: '優先度', exact: true })).toBeFocused()
      await userMenu(page).click()
      await expect(page.getByRole('menu')).toBeVisible()
      violations.push(...(await accessibilityViolations(page, 'ユーザーメニュー')))
      expect(violations).toEqual([])
    })
  })
}

test('the chosen theme overrides the system and stays after a reload', async ({ page, signIn }) => {
  await page.emulateMedia({ colorScheme: 'light' })
  await signIn('admin', '')
  const background = () => page.evaluate(() => getComputedStyle(document.body).backgroundColor)
  const light = await background()
  await page.getByRole('button', { name: 'ユーザーメニュー' }).click()
  await page.getByRole('menuitemradio', { name: 'ダーク' }).click()
  await expect(page.locator('html')).toHaveAttribute('data-theme', 'dark')
  expect(await background()).not.toBe(light)
  await page.reload()
  await expect(page.locator('html')).toHaveAttribute('data-theme', 'dark')
  await page.getByRole('button', { name: 'ユーザーメニュー' }).click()
  await page.getByRole('menuitemradio', { name: 'システムに合わせる' }).click()
  await expect(page.locator('html')).not.toHaveAttribute('data-theme')
  expect(await background()).toBe(light)
})

test('every page fits a 390px screen without scrolling sideways', async ({ page, signIn }) => {
  test.slow()
  await page.setViewportSize({ width: 390, height: 800 })
  await signIn('admin', 'admin/users')
  const stamp = String(Date.now())
  await page
    .getByLabel('メールアドレス', { exact: true })
    .fill(`a.person.with.a.rather.long.address.${stamp}@subsidiary.example.com`)
  await page.getByLabel('表示名', { exact: true }).fill(`長い名前の利用者 ${stamp}`)
  await page.getByRole('button', { name: '招待する' }).click()
  await expect(statusMessage(page)).toContainText('招待のメールを送りました')
  const overflowing: string[] = []
  for (const path of pages) {
    await page.goto(path.slice(1))
    await page.waitForLoadState('networkidle')
    if ((await pageOverflow(page)) > 0) overflowing.push(path)
  }
  expect(overflowing).toEqual([])
})
