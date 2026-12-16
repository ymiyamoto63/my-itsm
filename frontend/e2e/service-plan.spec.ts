import { createService, expect, signOut, test } from './fixtures'

test('an admin offers plans with options and agents see them', async ({ page, signIn }) => {
  const name = `ファイル共有 ${String(Date.now())}`
  await signIn('admin', '')
  const key = await createService(page, name, 'クラウド部')
  await page.getByRole('link', { name: 'プランとオプション' }).click()
  const plans = page.getByRole('region', { name: `${name} のプラン` })
  const options = page.getByRole('region', { name: `${name} のオプション` })
  await expect(plans.getByRole('listitem')).toHaveText([/標準/])

  await options.getByRole('button', { name: 'オプションを追加' }).click()
  await options.getByLabel('名前', { exact: true }).fill('版の履歴')
  await options.getByLabel('説明', { exact: true }).fill('30 日前の版まで戻せる')
  await options.getByRole('button', { name: '保存' }).click()
  await expect(options.getByText('30 日前の版まで戻せる')).toBeVisible()

  await plans.getByRole('button', { name: 'プランを追加' }).click()
  await plans.getByLabel('名前', { exact: true }).fill('標準')
  await expect(plans.getByText('このサービスに同じ名前のものがすでにあります。')).toBeVisible()
  await plans.getByLabel('名前', { exact: true }).fill('プレミアム')
  await plans.getByLabel('版の履歴').check()
  await plans.getByRole('button', { name: '保存' }).click()
  await expect(plans.getByRole('listitem')).toHaveText([
    /標準/,
    /プレミアム.*含むオプション: 版の履歴/,
  ])

  await plans.getByRole('button', { name: 'プレミアム を編集' }).click()
  await plans.getByLabel('稼働率の目標').fill('99.9999')
  await expect(plans.getByText('小数第 3 位までで入れてください。')).toBeVisible()
  await expect(plans.getByRole('button', { name: '保存' })).toBeDisabled()
  await plans.getByLabel('稼働率の目標').fill('99.95')
  await plans.getByRole('button', { name: '保存' }).click()
  await expect(plans.getByRole('listitem')).toHaveText([
    /標準/,
    /プレミアム.*稼働率の目標: 99\.95%/,
  ])

  await plans.getByRole('button', { name: 'プレミアム を 1 つ下位へ' }).click()
  await expect(plans.getByRole('listitem')).toHaveText([/プレミアム/, /標準/])

  await signOut(page)

  await signIn('cloud.regular', 'services')
  await page.getByLabel('サービスを絞り込む').fill(name)
  await page.getByRole('link', { name }).click()
  await page.getByRole('link', { name: 'プランとオプション' }).click()
  await expect(page).toHaveURL(new RegExp(`/services/${key}\\?section=offering$`))
  await expect(
    page.getByRole('region', { name: `${name} のプラン` }).getByRole('listitem'),
  ).toHaveText([/プレミアム/, /標準/])
  await expect(page.getByRole('button', { name: 'プランを追加' })).toHaveCount(0)
})
