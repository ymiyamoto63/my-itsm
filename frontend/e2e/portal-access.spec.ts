import { expect, signOut, test } from './fixtures'

test('an admin limits a portal to invited customers', async ({ page, signIn }) => {
  const key = `PAC${String(Date.now() % 1_000_000)}`
  const name = `人事の窓口 ${key}`
  await signIn('admin', '/admin/projects')
  await page.getByRole('button', { name: '新しいプロジェクト' }).click()
  await page.getByLabel('名前').fill(name)
  await page.getByLabel('キー').fill(key)
  await page.getByRole('button', { name: '作成' }).click()
  await page.getByRole('link', { name: 'ポータル' }).click()

  const access = page.getByRole('form', { name: 'ポータルを使えるお客様' })
  await access.getByLabel('招待したお客様と組織だけ').check()
  await access.getByRole('button', { name: '保存' }).click()
  await expect(access.getByRole('status')).toHaveText('保存しました')
  await signOut(page)

  await signIn('customer', '/')
  await expect(page.getByRole('link', { name: /IT ヘルプデスク/ }).first()).toBeVisible()
  await expect(page.getByRole('link', { name: new RegExp(name) })).toHaveCount(0)
  await signOut(page)

  await signIn('admin', `/admin/projects/${key}?section=portal`)
  await access.getByLabel('お客様を名前かメールで探す').fill('顧客 一郎')
  await access.getByRole('button', { name: '顧客 一郎 を招待' }).click()
  await expect(
    access.getByRole('list', { name: '招待したお客様' }).getByRole('listitem'),
  ).toContainText('顧客 一郎')
  await access.getByRole('button', { name: '保存' }).click()
  await expect(access.getByRole('status')).toHaveText('保存しました')
  await page.reload()
  await expect(
    access.getByRole('list', { name: '招待したお客様' }).getByRole('listitem'),
  ).toContainText('顧客 一郎')
  await signOut(page)

  await signIn('customer', '/')
  await page.getByRole('link', { name: new RegExp(name) }).click()
  await expect(page.getByRole('heading', { name })).toBeVisible()
})
