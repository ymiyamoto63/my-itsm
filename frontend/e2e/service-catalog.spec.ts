import { createService, expect, signOut, test } from './fixtures'

test('a department lead changes the tier of a service and agents find it there', async ({
  page,
  signIn,
}) => {
  const name = `経費精算システム ${String(Date.now())}`
  await signIn('admin', '')
  await createService(page, name)
  await page.goto('services')
  await page.getByLabel('サービスを絞り込む').fill(name)
  const tier3 = page.getByRole('region', { name: 'ティア 3 (一部の人の業務に響く)' })
  await expect(tier3.getByRole('heading', { name })).toBeVisible()
  await expect(
    page
      .getByRole('listitem')
      .filter({ hasText: name })
      .getByRole('link', { name: 'サービスの設定' }),
  ).toBeVisible()
  await signOut(page)

  await signIn('agent', 'services')
  await page.getByLabel('サービスを絞り込む').fill(name)
  await page.getByLabel(`${name} のティア`).selectOption({ label: 'ティア 1' })
  const tier1 = page.getByRole('region', { name: 'ティア 1 (止まると業務全体が止まる)' })
  await expect(tier1.getByRole('heading', { name })).toBeVisible()
  await expect(
    page
      .getByRole('listitem')
      .filter({ hasText: name })
      .getByRole('link', { name: 'サービスの設定' }),
  ).toHaveCount(0)
})
