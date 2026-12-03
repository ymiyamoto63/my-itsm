import { expect, signOut, test } from './fixtures'

const png = Buffer.from(
  'iVBORw0KGgoAAAANSUhEUgAAAAEAAAABCAYAAAAfFcSJAAAADUlEQVR42mNk+M9QDwADhgGAWjR9awAAAABJRU5ErkJggg==',
  'base64',
)

test('an admin names the service desk and sets its logo', async ({ page, signIn }) => {
  await signIn('admin', 'admin/branding')
  const name = `サンプル IT サービス ${String(Date.now())}`
  const sidebar = page.getByRole('complementary')

  await page.getByLabel('サービスデスクの名前').fill(name)
  await page.getByRole('button', { name: '名前を保存' }).click()
  await expect(page.getByRole('status')).toHaveText('保存しました')
  await expect(sidebar).toContainText(name)

  await page.getByLabel('画像を選ぶ').setInputFiles({
    name: 'logo.png',
    mimeType: 'image/png',
    buffer: png,
  })
  await expect(page.getByRole('img', { name: '今のロゴ' })).toBeVisible()
  await expect(sidebar.getByTestId('service-desk-logo')).toBeVisible()

  await page.getByRole('button', { name: 'ロゴを外す' }).click()
  await expect(page.getByText('ロゴはありません。')).toBeVisible()
  await expect(sidebar.getByTestId('service-desk-logo')).toBeHidden()

  await signOut(page)
  await expect(page.getByText(name)).toBeVisible()
})
