import { expect, signOut, test } from './fixtures'

test('an agent marks the services a request affects and sees it from the service', async ({
  page,
  signIn,
}) => {
  const stamp = String(Date.now())
  const service = `勤怠システム ${stamp}`
  const summary = `勤怠が打刻できない ${stamp}`
  await signIn('admin', 'services')
  await page.getByRole('button', { name: 'サービスを追加' }).click()
  await page.getByLabel('名前', { exact: true }).fill(service)
  await page
    .getByLabel('受け付けるサポート窓口')
    .selectOption({ label: 'ネットワーク サポート窓口' })
  await page.getByRole('button', { name: '保存' }).click()
  await expect(page.getByRole('heading', { name: service })).toBeVisible()
  await expect(
    page.getByRole('listitem').filter({ hasText: service }).getByText('責任者: エージェント 花子'),
  ).toBeVisible()
  await signOut(page)

  await signIn('customer', 'portal/NET')
  await page.getByRole('link', { name: /通信の障害/ }).click()
  await page.getByLabel('要約').fill(summary)
  await page.getByLabel('影響の大きさ').selectOption('自分だけ')
  await page.getByRole('button', { name: '送信' }).click()
  await expect(page).toHaveURL(/\/requests\/NET-\d+$/)
  const key = page.url().split('/').at(-1) ?? ''
  await signOut(page)

  await signIn('agent', `queue/${key}`)
  const card = page.getByRole('region', { name: '影響するサービス' })
  await card.getByLabel('サービスを付ける').selectOption({ label: service })
  await expect(card.getByText(service)).toBeVisible()
  await expect(card.getByText('(責任者: エージェント 花子)')).toBeVisible()

  await page.goto('services')
  await page.getByLabel('サービスを絞り込む').fill(stamp)
  await page.getByRole('button', { name: '未解決の依頼 1 件' }).click()
  const open = page.getByRole('region', { name: `${service} の未解決の依頼` })
  await open.getByRole('link', { name: new RegExp(summary) }).click()
  await expect(page).toHaveURL(new RegExp(`/queue/${key}$`))
  await page
    .getByRole('region', { name: '影響するサービス' })
    .getByRole('button', { name: `${service} を外す` })
    .click()
  await expect(page.getByRole('region', { name: '影響するサービス' })).toContainText(
    'まだ付けていません。',
  )
  await signOut(page)

  await signIn('admin', 'services')
  page.once('dialog', (dialog) => dialog.accept())
  await page.getByRole('button', { name: `${service} を削除` }).click()
  await expect(page.getByRole('heading', { name: service })).toHaveCount(0)
})
