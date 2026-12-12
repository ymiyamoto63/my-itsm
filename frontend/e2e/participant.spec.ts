import { expect, test, openSection } from './fixtures'
import { requirement } from './requirement'

test(
  'a customer adds a colleague and an address without an account in one box',
  requirement('R65-3-1'),
  async ({ page, signIn, browser }) => {
    const summary = `会議室のプロジェクター ${String(Date.now())}`
    await signIn('customer', 'portal/NET')
    await page.getByRole('link', { name: /通信の障害/ }).click()
    await page.getByLabel('件名').fill(summary)
    await page.getByLabel('影響の大きさ').selectOption('自分だけ')
    await page.getByRole('radio', { name: /^自分だけ/ }).check()
    await page.getByRole('button', { name: '送信' }).click()
    await expect(page).toHaveURL(/\/requests\/NET-\d+$/)
    const key = page.url().split('/').at(-1) ?? ''

    const card = page.getByRole('region', { name: '関係者' })
    await openSection(page, '関係者')
    await expect(card.getByText('関係者はいません。')).toBeVisible()
    await card.getByLabel('関係者のメールアドレス').fill('customer2@example.com')
    await card.getByRole('button', { name: '追加' }).click()
    await expect(card.getByRole('listitem')).toHaveCount(1)
    await card.getByLabel('関係者のメールアドレス').fill('manager@example.com')
    await card.getByRole('button', { name: '追加' }).click()
    await expect(card.getByRole('listitem')).toHaveCount(2)
    await expect(card.getByRole('listitem').nth(1)).toContainText(
      'manager@example.com (メールだけ)',
    )

    const colleagueContext = await browser.newContext()
    const colleague = await colleagueContext.newPage()
    await colleague.goto('requests')
    await colleague.getByLabel('メールアドレス').fill('customer2@example.com')
    await colleague.getByLabel('パスワード').fill('password')
    await colleague.getByRole('button', { name: 'ログイン' }).click()
    await colleague.getByRole('link', { name: new RegExp(summary) }).click()
    await colleague.getByRole('textbox', { name: '返信' }).fill('隣の部屋も映りません')
    await colleague.getByRole('button', { name: '返信する' }).click()
    await expect(colleague.getByText('隣の部屋も映りません')).toBeVisible()

    await colleague
      .getByRole('region', { name: '関係者' })
      .getByRole('button', { name: 'この依頼から抜ける' })
      .click()
    await expect(colleague).toHaveURL(/\/requests$/)
    await expect(colleague.getByRole('link', { name: new RegExp(summary) })).toHaveCount(0)
    await colleagueContext.close()

    await page.goto(`requests/${key}`)
    await expect(page.getByText('隣の部屋も映りません')).toBeVisible()
    await expect(page.getByRole('region', { name: '関係者' }).getByRole('listitem')).toHaveCount(1)
  },
)

test(
  'a customer copies the request to a colleague without an account',
  requirement('R58-2-1'),
  async ({ page, signIn }) => {
    const summary = `共有したい依頼 ${String(Date.now())}`
    await signIn('customer', 'portal/NET')
    await page.getByRole('link', { name: /通信の障害/ }).click()
    await page.getByLabel('件名').fill(summary)
    await page.getByLabel('影響の大きさ').selectOption('自分だけ')
    await page.getByRole('radio', { name: /^自分だけ/ }).check()
    await page.getByRole('button', { name: '送信' }).click()
    await expect(page).toHaveURL(/\/requests\/NET-\d+$/)

    const card = page.getByRole('region', { name: '関係者' })
    await openSection(page, '関係者')
    await expect(card.getByText('関係者はいません。')).toBeVisible()
    await card.getByLabel('関係者のメールアドレス').fill('manager@example.com')
    await card.getByRole('button', { name: '追加' }).click()
    await expect(card.getByRole('listitem')).toContainText(['manager@example.com'])

    await card.getByRole('button', { name: 'manager@example.com を外す' }).click()
    await expect(card.getByText('関係者はいません。')).toBeVisible()
  },
)
