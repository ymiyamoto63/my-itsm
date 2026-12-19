import { choose, expect, signOut, test } from './fixtures'

test('an automation rule answers and assigns new requests', async ({ page, signIn }) => {
  const key = `AU${String(Date.now() % 1_000_000)}`
  await signIn('admin', 'services')
  await page.getByRole('button', { name: 'サービスを追加' }).click()
  await page.getByLabel('名前').fill('自動化のサービス')
  await page.getByLabel('キー').fill(key)
  await page.getByLabel('主管部').selectOption('システム管理部')
  await page.getByRole('button', { name: '作成' }).click()
  await page.getByRole('button', { name: /リクエストタイプを追加/ }).click()
  await page.getByLabel('リクエストタイプ名').fill('パスワード')
  await page.getByRole('button', { name: '保存' }).click()
  await expect(page.getByRole('button', { name: /パスワード/ })).toBeVisible()

  await page.getByRole('link', { name: '自動化' }).click()
  await page.getByRole('button', { name: 'ルールを追加' }).click()
  await page.getByLabel('ルール名').fill('受付の自動返信')
  await page.getByLabel('パスワード').check()
  await page.getByLabel('コメントの本文').fill('受け付けました。担当者からご連絡します。')
  await page.getByRole('button', { name: '操作を追加' }).click()
  await page.getByLabel('2 番目の操作').selectOption('ASSIGN')
  await page.getByLabel('担当者を変える').selectOption({ label: 'システム管理 社員' })
  await page.getByRole('button', { name: '保存' }).click()
  const rule = page.getByRole('article', { name: '受付の自動返信' })
  await expect(rule).toContainText('依頼が作られたとき')
  await expect(rule).toContainText('担当者を システム管理 社員 にする')
  await signOut(page)

  await signIn('customer', `portal/${key}`)
  await page.getByRole('link', { name: /パスワード/ }).click()
  await page.getByLabel('件名').fill('パスワードを忘れました')
  await page.getByRole('button', { name: '送信' }).click()
  await expect(page.getByText('受け付けました。担当者からご連絡します。')).toBeVisible()
  await expect(page.getByText('サポート', { exact: true })).toBeVisible()
  const requestKey = page.url().split('/').at(-1) ?? ''
  await signOut(page)

  await signIn('system.regular', `queue/${requestKey}`)
  await expect(
    page.getByText('自動化ルール「受付の自動返信」が担当者を システム管理 社員 さんにしました'),
  ).toBeVisible()
  await signOut(page)

  await signIn('admin', `services/${key}?section=automation`)
  await page.getByRole('button', { name: '実行記録' }).click()
  await expect(page.getByText('成功')).toBeVisible()
  await expect(page.getByRole('link', { name: requestKey })).toBeVisible()

  await page.getByRole('button', { name: '編集', exact: true }).click()
  await expect(page.getByLabel('ルール名')).toHaveValue('受付の自動返信')
  await page.getByLabel('有効').uncheck()
  await page.getByRole('button', { name: '保存' }).click()
  await expect(rule).toContainText('停止中')
})

test('an admin sets a rule to resolve requests left waiting for the customer', async ({
  page,
  signIn,
}) => {
  await signIn('admin', 'services/NET?section=automation')
  await page.getByRole('button', { name: 'ルールを追加' }).click()
  await page.getByLabel('ルール名').fill('返信がなければ解決')
  await page.getByLabel('同じステータスのまま時間がたったとき').check()
  const wait = page.getByLabel('どれだけ同じステータスのままなら動くか')
  await expect(wait).toHaveValue('24')
  await page.getByLabel('数え方').selectOption('BUSINESS_DAYS')
  await expect(wait).toHaveValue('5')
  await wait.fill('10')
  await page.getByLabel('お客様の返信待ち').check()
  await page.getByLabel('1 番目の操作').selectOption('MOVE_TO')
  await page.getByLabel('ステータスを移す').selectOption({ label: '解決済み' })
  await page.getByRole('button', { name: '操作を追加' }).click()
  await page.getByLabel('2 番目の操作').selectOption('NOTIFY')
  await page.getByLabel('メールの宛先').selectOption('ADDRESS')
  await page.getByLabel('宛先のメールアドレス').fill('it-team@example.com')
  await page.getByLabel('メールの件名').fill('返信がないので解決しました')
  await page.getByLabel('メールの本文').fill('必要ならお客様に確認してください。')
  await page.getByRole('button', { name: '操作を追加' }).click()
  await page.getByLabel('3 番目の操作').selectOption('WEBHOOK')
  await page.getByLabel('Webhook の URL').fill('https://hooks.example.com/desk')
  await page.getByRole('button', { name: '保存' }).click()
  const rule = page.getByRole('article', { name: '返信がなければ解決' })
  await expect(rule).toContainText('同じステータスのまま 10 営業日たったとき')
  await expect(rule).toContainText('「解決済み」に移す')
  await expect(rule).toContainText('it-team@example.comにメール「返信がないので解決しました」')
  await expect(rule).toContainText('Webhook https://hooks.example.com/desk')
  await rule.getByRole('button', { name: '削除' }).click()
  await page.getByRole('alertdialog').getByRole('button', { name: '削除' }).click()
  await expect(rule).toHaveCount(0)
})

test('a rule notes priority changes on requests with its label', async ({ page, signIn }) => {
  const key = `AP${String(Date.now() % 1_000_000)}`
  await signIn('admin', 'services')
  await page.getByRole('button', { name: 'サービスを追加' }).click()
  await page.getByLabel('名前').fill('優先度の記録')
  await page.getByLabel('キー').fill(key)
  await page.getByLabel('主管部').selectOption('システム管理部')
  await page.getByRole('button', { name: '作成' }).click()
  await page.getByRole('button', { name: /リクエストタイプを追加/ }).click()
  await page.getByLabel('リクエストタイプ名').fill('相談')
  await page.getByRole('button', { name: '保存' }).click()
  await expect(page.getByRole('button', { name: /相談/ })).toBeVisible()

  await page.getByRole('link', { name: '自動化' }).click()
  await page.getByRole('button', { name: 'ルールを追加' }).click()
  await page.getByLabel('ルール名').fill('優先度の変更を残す')
  await page.getByLabel('優先度が変わったとき').check()
  await page.getByLabel('ラベル (どれかが付いている依頼)').fill('至急')
  await page.getByLabel('コメントの本文').fill('優先度が変わったので見直してください')
  await page.getByLabel('社内メモにする').check()
  await page.getByRole('button', { name: '保存' }).click()
  const rule = page.getByRole('article', { name: '優先度の変更を残す' })
  await expect(rule).toContainText('優先度が変わったとき')
  await expect(rule).toContainText('ラベル「至急」')
  await signOut(page)

  await signIn('customer', `portal/${key}`)
  await page.getByRole('link', { name: /相談/ }).click()
  await page.getByLabel('件名').fill('急ぎかもしれません')
  await page.getByRole('button', { name: '送信' }).click()
  await expect(page.getByRole('heading', { name: '急ぎかもしれません' })).toBeVisible()
  const requestKey = page.url().split('/').at(-1) ?? ''
  await signOut(page)

  await signIn('system.regular', `queue/${requestKey}`)
  await choose(page.getByLabel('優先度', { exact: true }), '高')
  await expect(page.getByText('優先度を「中」から「高」に変更しました')).toBeVisible()
  await expect(page.getByText('優先度が変わったので見直してください')).toHaveCount(0)
  const labels = page.getByLabel('ラベル', { exact: true })
  await labels.fill('至急')
  await labels.press('Enter')
  await expect(page.getByText('ラベルを「至急」にしました')).toBeVisible()
  await choose(page.getByLabel('優先度', { exact: true }), '最高')
  await expect(page.getByText('優先度が変わったので見直してください')).toBeVisible()
})

test('a rule labels a request and hands it to a team', async ({ page, request, signIn }) => {
  const stamp = String(Date.now())
  const ruleName = `アカウントへ ${stamp}`
  const summary = `振り分けの確認 ${stamp}`
  const route = `route-${stamp}`
  const raw = [
    `Message-ID: <${stamp}@automation.e2e.example>`,
    'From: customer@example.com',
    'To: net@support.my-itsm.example',
    `Subject: =?UTF-8?B?${Buffer.from(summary).toString('base64')}?=`,
    'Content-Type: text/plain; charset=UTF-8',
    '',
    'アカウントのことです',
  ].join('\r\n')
  const mailed = await request.post('api/inbound-mail', {
    headers: { Authorization: 'Bearer dev-inbound-mail-token', 'Content-Type': 'message/rfc822' },
    data: raw,
  })
  expect(mailed.ok()).toBe(true)

  await signIn('admin', 'services/NET?section=automation')
  await page.getByRole('button', { name: 'ルールを追加' }).click()
  await page.getByLabel('ルール名').fill(ruleName)
  await page.getByLabel('優先度が変わったとき').check()
  await page.getByLabel('ラベル (どれかが付いている依頼)').fill(route)
  await page.getByLabel('1 番目の操作').selectOption('HAND_OVER')
  await page.getByLabel('チームに振り分ける').selectOption({ label: 'アカウント' })
  await page.getByRole('button', { name: '操作を追加' }).click()
  await page.getByLabel('2 番目の操作').selectOption('ADD_LABEL')
  await page.getByLabel('ラベルを付ける').fill('引き継ぎ')
  await page.getByRole('button', { name: '保存' }).click()
  const rule = page.getByRole('article', { name: ruleName })
  await expect(rule).toContainText('チーム「アカウント」に振り分ける')
  await expect(rule).toContainText('ラベル「引き継ぎ」を付ける')
  await signOut(page)

  await signIn('network.lead', 'queue?view=open')
  await page.getByRole('link', { name: summary }).click()
  const labels = page.getByLabel('ラベル', { exact: true })
  await labels.fill(route)
  await labels.press('Enter')
  await expect(page.getByText(`ラベルを「${route}」にしました`)).toBeVisible()
  await choose(page.getByLabel('優先度', { exact: true }), '高')
  await expect(
    page.getByText(`自動化ルール「${ruleName}」が担当チームを アカウント にしました`),
  ).toBeVisible()
  await expect(
    page.getByRole('complementary').getByRole('button', { name: 'ラベル「引き継ぎ」を外す' }),
  ).toBeVisible()
})
