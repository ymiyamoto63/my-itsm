import { expect, test } from './fixtures'
import { requirement } from './requirement'

test(
  'customers cannot create their own accounts and admins have no setting to allow it',
  requirement('R66-1-1'),
  async ({ page, browser, signIn }) => {
    await signIn('admin', 'admin/users')
    await expect(page.getByRole('heading', { name: 'ユーザー' }).first()).toBeVisible()
    await expect(page.getByLabel('お客様が自分でアカウントを作れるようにする')).toHaveCount(0)

    const context = await browser.newContext()
    const visitor = await context.newPage()
    await visitor.goto('login')
    await expect(visitor.getByRole('link', { name: 'パスワードを忘れたとき' })).toBeVisible()
    await expect(visitor.getByRole('link', { name: 'アカウントを作る' })).toHaveCount(0)
    await context.close()
  },
)
