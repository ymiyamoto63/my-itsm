import { expect, test } from './fixtures'

test('a customer finds request types and articles of every support desk from the help center', async ({
  page,
  signIn,
}) => {
  await signIn('customer', '')
  const search = page.getByRole('searchbox', { name: 'すべてのサポート窓口から探す' })

  await search.fill('パスワード')
  const articles = page.getByRole('region', { name: '記事を読む' })
  await expect(articles.getByRole('link', { name: /パスワードを忘れたとき/ })).toBeVisible()

  await search.fill('アカウント')
  const types = page.getByRole('region', { name: '依頼する' })
  await expect(types.getByRole('link', { name: /アカウントの申請/ })).toContainText(
    'ネットワーク サポート窓口 · 申請',
  )
  await expect(types.getByRole('link', { name: /問題の調査/ })).toHaveCount(0)

  await search.fill('見つからないことば')
  await expect(
    page.getByText('「見つからないことば」に当てはまる依頼の種類も記事もありません。'),
  ).toContainText('下のサポート窓口から選んでください')

  await search.fill('アカウント')
  await types.getByRole('link', { name: /アカウントの申請/ }).click()
  await expect(page.getByLabel('要約')).toBeVisible()
})
