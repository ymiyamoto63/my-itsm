import { expect, signOut, test } from './fixtures'

test('an automation rule answers and assigns new requests', async ({ page, signIn }) => {
  const key = `AU${String(Date.now() % 1_000_000)}`
  await signIn('admin', '/admin/projects')
  await page.getByRole('button', { name: '新しいプロジェクト' }).click()
  await page.getByLabel('名前').fill('自動化の窓口')
  await page.getByLabel('キー').fill(key)
  await page.getByRole('button', { name: '作成' }).click()
  await page.getByRole('button', { name: /新しいリクエストタイプ/ }).click()
  await page.getByLabel('リクエストタイプ名').fill('パスワード')
  await page.getByRole('button', { name: '保存' }).click()
  await expect(page.getByRole('button', { name: /パスワード/ })).toBeVisible()

  await page.getByRole('link', { name: '自動化' }).click()
  await page.getByRole('button', { name: '新しいルール' }).click()
  await page.getByLabel('ルール名').fill('受付の自動返信')
  await page.getByLabel('パスワード').check()
  await page.getByLabel('コメントの本文').fill('受け付けました。担当者からご連絡します。')
  await page.getByRole('button', { name: '操作を追加' }).click()
  await page.getByLabel('2 番目の操作').selectOption('ASSIGN')
  await page.getByLabel('担当者を変える').selectOption({ label: 'エージェント 花子' })
  await page.getByRole('button', { name: '保存' }).click()
  const rule = page.getByRole('article', { name: '受付の自動返信' })
  await expect(rule).toContainText('依頼が作られたとき')
  await expect(rule).toContainText('担当者を エージェント 花子 にする')
  await signOut(page)

  await signIn('customer', `/portal/${key}`)
  await page.getByRole('link', { name: /パスワード/ }).click()
  await page.getByLabel('要約').fill('パスワードを忘れました')
  await page.getByRole('button', { name: '送信' }).click()
  await expect(page.getByText('受け付けました。担当者からご連絡します。')).toBeVisible()
  await expect(page.getByText('サポート', { exact: true })).toBeVisible()
  const requestKey = page.url().split('/').at(-1) ?? ''
  await signOut(page)

  await signIn('agent', `/queue/${requestKey}`)
  await expect(
    page.getByText('自動化ルール「受付の自動返信」が担当者を エージェント 花子 さんにしました'),
  ).toBeVisible()
  await signOut(page)

  await signIn('admin', `/admin/projects/${key}?section=automation`)
  await page.getByRole('button', { name: '実行記録' }).click()
  await expect(page.getByText('成功')).toBeVisible()
  await expect(page.getByRole('link', { name: requestKey })).toBeVisible()

  await page.getByRole('button', { name: '編集' }).click()
  await expect(page.getByLabel('ルール名')).toHaveValue('受付の自動返信')
  await page.getByLabel('有効').uncheck()
  await page.getByRole('button', { name: '保存' }).click()
  await expect(rule).toContainText('停止中')
})

test('an admin sets a rule to resolve requests left waiting for the customer', async ({
  page,
  signIn,
}) => {
  await signIn('admin', '/admin/projects/IT?section=automation')
  await page.getByRole('button', { name: '新しいルール' }).click()
  await page.getByLabel('ルール名').fill('返信がなければ解決')
  await page.getByLabel('更新がないまま時間がたったとき').check()
  await expect(page.getByLabel('何時間更新がなければ動くか')).toHaveValue('24')
  await page.getByLabel('何時間更新がなければ動くか').fill('72')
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
  await expect(rule).toContainText('72 時間更新がないとき')
  await expect(rule).toContainText('「解決済み」に移す')
  await expect(rule).toContainText('it-team@example.comにメール「返信がないので解決しました」')
  await expect(rule).toContainText('Webhook https://hooks.example.com/desk')
  await rule.getByRole('button', { name: '削除' }).click()
  await page.getByRole('alertdialog').getByRole('button', { name: '削除' }).click()
  await expect(rule).toHaveCount(0)
})

test('a rule notes every priority change an agent makes', async ({ page, signIn }) => {
  const key = `AP${String(Date.now() % 1_000_000)}`
  await signIn('admin', '/admin/projects')
  await page.getByRole('button', { name: '新しいプロジェクト' }).click()
  await page.getByLabel('名前').fill('優先度の記録')
  await page.getByLabel('キー').fill(key)
  await page.getByRole('button', { name: '作成' }).click()
  await page.getByRole('button', { name: /新しいリクエストタイプ/ }).click()
  await page.getByLabel('リクエストタイプ名').fill('相談')
  await page.getByRole('button', { name: '保存' }).click()
  await expect(page.getByRole('button', { name: /相談/ })).toBeVisible()

  await page.getByRole('link', { name: '自動化' }).click()
  await page.getByRole('button', { name: '新しいルール' }).click()
  await page.getByLabel('ルール名').fill('優先度の変更を残す')
  await page.getByLabel('優先度が変わったとき').check()
  await page.getByLabel('コメントの本文').fill('優先度が変わったので見直してください')
  await page.getByLabel('社内メモにする').check()
  await page.getByRole('button', { name: '保存' }).click()
  await expect(page.getByRole('article', { name: '優先度の変更を残す' })).toContainText(
    '優先度が変わったとき',
  )
  await signOut(page)

  await signIn('customer', `/portal/${key}`)
  await page.getByRole('link', { name: /相談/ }).click()
  await page.getByLabel('要約').fill('急ぎかもしれません')
  await page.getByRole('button', { name: '送信' }).click()
  await expect(page.getByRole('heading', { name: '急ぎかもしれません' })).toBeVisible()
  const requestKey = page.url().split('/').at(-1) ?? ''
  await signOut(page)

  await signIn('agent', `/queue/${requestKey}`)
  await page.getByLabel('優先度').selectOption('HIGH')
  await expect(page.getByText('優先度が変わったので見直してください')).toBeVisible()
})
