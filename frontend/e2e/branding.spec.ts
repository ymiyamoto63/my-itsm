import { expect, test } from './fixtures'

const png = Buffer.from(
  'iVBORw0KGgoAAAANSUhEUgAAAAEAAAABCAYAAAAfFcSJAAAADUlEQVR42mNk+M9QDwADhgGAWjR9awAAAABJRU5ErkJggg==',
  'base64',
)

test('an admin names their service desk and sets its logo without touching another desk', async ({
  page,
  signIn,
}) => {
  await signIn('admin', '../beta/admin/branding')
  const name = `ベータ工業 ${String(Date.now())}`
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

  const download = page.waitForEvent('download')
  await page.getByRole('link', { name: 'ZIP をダウンロード' }).click()
  expect((await download).suggestedFilename()).toBe('beta-export.zip')

  await page.goto('../default/password-reset')
  await expect(page.getByText('サンプル商事')).toBeVisible()
  await expect(page.getByText(name)).toBeHidden()
})
