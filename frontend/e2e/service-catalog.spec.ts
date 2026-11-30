import { expect, test } from './fixtures'

test('an admin lists a service by tier and agents find it there', async ({ page, signIn }) => {
  const name = `経費精算システム ${String(Date.now())}`
  await signIn('admin', '/services')
  await page.getByRole('button', { name: 'サービスを追加' }).click()
  await page.getByLabel('名前', { exact: true }).fill(name)
  await page
    .getByLabel('ティア', { exact: true })
    .selectOption({ label: 'ティア 2 (多くの人の業務に響く)' })
  await page.getByLabel('説明', { exact: true }).fill('立て替えた経費を申請して承認する')
  await page.getByRole('button', { name: '保存' }).click()
  const tier2 = page.getByRole('region', { name: 'ティア 2 (多くの人の業務に響く)' })
  await expect(tier2.getByRole('heading', { name })).toBeVisible()

  await page.getByRole('button', { name: `${name} を編集` }).click()
  await page
    .getByLabel('ティア', { exact: true })
    .selectOption({ label: 'ティア 1 (止まると業務全体が止まる)' })
  await page.getByRole('button', { name: '保存' }).click()
  const tier1 = page.getByRole('region', { name: 'ティア 1 (止まると業務全体が止まる)' })
  await expect(tier1.getByRole('heading', { name })).toBeVisible()

  await page.getByRole('button', { name: 'サービスを追加' }).click()
  await page.getByLabel('名前', { exact: true }).fill(name)
  await expect(page.getByText('同じ名前のサービスがすでにあります。')).toBeVisible()
  await expect(page.getByRole('button', { name: '保存' })).toBeDisabled()
  await page.getByRole('button', { name: 'やめる' }).click()
  await page.getByRole('button', { name: 'ログアウト' }).click()

  await signIn('agent', '/services')
  await page.getByLabel('サービスを絞り込む').fill('経費精算')
  await expect(page.getByRole('heading', { name })).toBeVisible()
  await expect(page.getByRole('button', { name: `${name} を編集` })).toHaveCount(0)
  await page.getByRole('button', { name: 'ログアウト' }).click()

  await signIn('admin', '/services')
  page.once('dialog', (dialog) => dialog.accept())
  await page.getByRole('button', { name: `${name} を削除` }).click()
  await expect(page.getByRole('heading', { name })).toHaveCount(0)
})
