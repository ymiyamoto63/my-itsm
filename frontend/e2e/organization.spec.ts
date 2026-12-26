import { expect, signOut, test, confirmIn } from './fixtures'
import { requirement } from './requirement'

test('a customer shares a request with their organization', async ({ page, signIn, browser }) => {
  const organization = `総務部 ${String(Date.now())}`
  const summary = `会議室のプロジェクターが映らない ${String(Date.now())}`

  await signIn('admin', 'admin/organizations')
  await page.getByRole('textbox', { name: '組織名' }).fill(organization)
  await page.getByRole('button', { name: '組織を追加' }).click()
  await expect(page.getByRole('button', { name: organization, exact: true })).toHaveAttribute(
    'aria-current',
    'true',
  )
  const email = page.getByRole('textbox', { name: 'お客様のメールアドレス' })
  await email.fill('customer@example.com')
  await page.getByRole('button', { name: 'メンバーを追加' }).click()
  await expect(page.getByText('顧客 一郎')).toBeVisible()
  await email.fill('customer2@example.com')
  await page.getByRole('button', { name: 'メンバーを追加' }).click()
  await expect(page.getByText('顧客 二郎')).toBeVisible()
  await signOut(page)

  await signIn('customer', 'portal/SYS')
  await page.getByRole('link', { name: /使い方の質問/ }).click()
  await page.getByLabel('件名').fill(summary)
  await page.getByRole('radio', { name: new RegExp(`^${organization} に共有`) }).check()
  await page.getByRole('button', { name: '送信' }).click()
  await expect(page.getByText(`${organization} に共有`).first()).toBeVisible()

  const colleagueContext = await browser.newContext()
  const colleague = await colleagueContext.newPage()
  await colleague.goto('requests')
  await colleague.getByLabel('メールアドレス').fill('customer2@example.com')
  await colleague.getByLabel('パスワード').fill('password')
  await colleague.getByRole('button', { name: 'ログイン' }).click()
  await colleague.getByRole('tab', { name: /組織の依頼/ }).click()
  await colleague.getByRole('radio', { name: new RegExp(`^${organization}`) }).click()
  await colleague.getByRole('link', { name: new RegExp(summary) }).click()
  await colleague.getByRole('textbox', { name: '返信' }).fill('別の会議室でも映りません')
  await colleague.getByRole('button', { name: '返信する' }).click()
  await expect(colleague.getByText('別の会議室でも映りません')).toBeVisible()
  await expect(colleague.getByRole('button', { name: '解決済みにする' })).toHaveCount(0)
  await colleagueContext.close()

  await expect(page.getByText('別の会議室でも映りません')).toBeVisible()
})

test(
  'requests are shared with the organization by default and the reporter can take it back',
  requirement('R68-3-2'),
  async ({ page, signIn, browser }) => {
    const summary = `複合機の紙詰まり ${String(Date.now())}`

    await signIn('customer', 'portal/NET')
    await page.getByRole('link', { name: /通信の障害/ }).click()
    await page.getByLabel('件名').fill(summary)
    await page.getByLabel('影響の大きさ').selectOption('チーム全体')
    await expect(page.getByRole('radio', { name: /^サンプル商事 に共有/ })).toBeChecked()
    await page.getByRole('button', { name: '送信' }).click()
    await expect(page.getByText('サンプル商事 に共有').first()).toBeVisible()

    const colleagueContext = await browser.newContext()
    const colleague = await colleagueContext.newPage()
    await colleague.goto('requests')
    await colleague.getByLabel('メールアドレス').fill('customer2@example.com')
    await colleague.getByLabel('パスワード').fill('password')
    await colleague.getByRole('button', { name: 'ログイン' }).click()
    await expect(colleague.getByRole('tab', { name: /自分の依頼/ })).toHaveAttribute(
      'aria-selected',
      'true',
    )
    await expect(colleague.getByRole('link', { name: new RegExp(summary) })).toHaveCount(0)
    await colleague.getByRole('tab', { name: /組織の依頼/ }).click()
    await expect(colleague).toHaveURL(/view=organization/)
    await colleague.getByRole('searchbox', { name: '依頼を探す' }).fill(summary)
    await expect(colleague.getByRole('link', { name: new RegExp(summary) })).toContainText(
      '顧客 一郎',
    )
    const progress = colleague.getByRole('radiogroup', { name: '対応状況' })
    await expect(progress.getByRole('radio', { name: /すべて/ })).toContainText('1')
    await expect(progress.getByRole('radio', { name: /完了/ })).toContainText('0')

    const otherCompanyContext = await browser.newContext()
    const otherCompany = await otherCompanyContext.newPage()
    await otherCompany.goto(new URL(page.url()).pathname)
    await otherCompany.getByLabel('メールアドレス').fill('customer3@example.com')
    await otherCompany.getByLabel('パスワード').fill('password')
    await otherCompany.getByRole('button', { name: 'ログイン' }).click()
    await expect(otherCompany.getByText('この依頼は見つかりませんでした。')).toBeVisible()
    await expect(otherCompany.getByText(summary)).toHaveCount(0)
    await otherCompanyContext.close()

    await page
      .getByRole('region', { name: '共有先' })
      .getByRole('radio', { name: /^自分だけ/ })
      .check()
    await expect(
      page.getByRole('region', { name: '共有先' }).getByRole('radio', { name: /^自分だけ/ }),
    ).toBeChecked()
    await expect(page.locator('[data-test="shared-with"]')).toHaveCount(0)

    await colleague.reload()
    await expect(colleague.getByRole('tab', { name: /組織の依頼/ })).toHaveAttribute(
      'aria-selected',
      'true',
    )
    await expect(colleague.getByRole('link', { name: new RegExp(summary) })).toHaveCount(0)
    await colleagueContext.close()

    await page.getByRole('link', { name: '依頼の状況' }).first().click()
    await expect(page.getByRole('link', { name: new RegExp(summary) })).toContainText('自分だけ')
  },
)

test('an admin groups organizations under customer companies', async ({ page, signIn }) => {
  const company = `東西物産 ${String(Date.now())}`
  const branch = `${company} 名古屋支店`

  await signIn('admin', 'admin/organizations')
  await page.getByRole('textbox', { name: '企業名' }).fill(company)
  await page.getByRole('button', { name: '企業を追加' }).click()
  await expect(
    page.getByRole('button', { name: `顧客企業 ${company}`, exact: true }),
  ).toHaveAttribute('aria-current', 'true')

  await page.getByRole('textbox', { name: '組織名' }).fill(branch)
  await page.getByRole('combobox', { name: '組織を入れる顧客企業' }).selectOption(company)
  await page.getByRole('button', { name: '組織を追加' }).click()
  await expect(page.getByRole('button', { name: branch, exact: true })).toHaveAttribute(
    'aria-current',
    'true',
  )
  await expect(page.getByRole('combobox', { name: '顧客企業', exact: true })).toHaveValue(/.+/)

  await page.getByRole('combobox', { name: '顧客企業', exact: true }).selectOption('サンプル工業')
  await page.getByRole('button', { name: '顧客企業を移す' }).click()
  await expect(page.getByRole('button', { name: '顧客企業を移す' })).toBeDisabled()

  await page.getByRole('button', { name: `顧客企業 ${company}`, exact: true }).click()
  await expect(page.getByText('この企業にはまだ組織がありません。')).toBeVisible()
  const contracts = page.getByRole('region', { name: '契約' })
  await contracts.getByRole('combobox', { name: 'サービス' }).selectOption('クラウド基盤')
  await contracts.getByLabel('プラン', { exact: true }).selectOption('プレミアム')
  await contracts.getByRole('checkbox', { name: '追加のストレージ' }).check()
  await contracts.getByLabel('開始日').fill('2026-04-01')
  await contracts.getByRole('button', { name: '契約を追加' }).click()
  const contract = contracts.getByRole('listitem').filter({ hasText: '2026-04-01' })
  await expect(contract).toContainText(`${company} (企業全体)`)
  await expect(contract).toContainText('2026-04-01 〜 期限なし')
  await expect(contract).toContainText('プラン: プレミアム')
  await expect(contract).toContainText('オプション: 長期バックアップ (プランに含まれる)')
  await expect(contract).toContainText('オプション: 追加のストレージ')
  await contracts
    .getByRole('button', { name: 'クラウド基盤 の契約のプランとオプションを変更' })
    .click()
  await contract.getByLabel('プラン', { exact: true }).selectOption('標準')
  await contract.getByRole('checkbox', { name: '追加のストレージ' }).uncheck()
  await contract.getByRole('button', { name: '保存' }).click()
  await expect(contract).toContainText('プラン: 標準')
  await expect(contract).not.toContainText('オプション:')
  await contracts.getByRole('button', { name: 'クラウド基盤 の契約の期間を変更' }).click()
  await contracts.getByLabel('終了日').first().fill('2026-04-30')
  await contracts.getByRole('button', { name: '保存' }).click()
  await expect(contract).toContainText('2026-04-01 〜 2026-04-30')
  await expect(contract.getByText('終了', { exact: true })).toBeVisible()
  await page.getByRole('button', { name: '企業を削除' }).click()
  await confirmIn(page, '削除')
  await expect(page.getByRole('button', { name: `顧客企業 ${company}`, exact: true })).toHaveCount(
    0,
  )
})
