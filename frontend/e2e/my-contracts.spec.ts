import { expect, test } from './fixtures'

test('a customer sees the contracts of their company and shares a request with all of it', async ({
  page,
  signIn,
}) => {
  const summary = `全社で見たい相談 ${String(Date.now())}`
  await signIn('customer', 'contracts')
  const contracts = page.getByRole('list', { name: '契約' })
  const mail = contracts
    .getByRole('listitem')
    .filter({ has: page.getByText('クラウド基盤', { exact: true }) })
  await expect(mail).toContainText('サンプル商事 (企業全体)')
  await expect(mail).toContainText('契約中')
  await expect(mail).toContainText('プラン: プレミアム')
  await expect(mail).toContainText('オプション: 追加のストレージ')
  await expect(contracts.getByRole('listitem').filter({ hasText: 'VPN' })).toHaveCount(0)

  await page.goto('portal/NET')
  await page.getByRole('link', { name: /通信の障害/ }).click()
  await page.getByLabel('件名').fill(summary)
  await page.getByLabel('影響の大きさ').selectOption('自分だけ')
  await page.getByRole('radio', { name: /^サンプル商事 全体 に共有/ }).check()
  await page.getByRole('button', { name: '送信' }).click()
  await expect(page).toHaveURL(/\/requests\/NET-\d+$/)
  await expect(page.getByText('サンプル商事 全体 に共有').first()).toBeVisible()

  await page.getByRole('link', { name: '依頼の状況' }).first().click()
  await page.getByRole('tab', { name: /組織の依頼/ }).click()
  await page.getByRole('radio', { name: /^サンプル商事 全体/ }).click()
  await expect(page.getByRole('link', { name: new RegExp(summary) })).toBeVisible()
})
