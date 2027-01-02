import { confirmIn, expect, signOut, test } from './fixtures'

function localDay(daysAhead: number): string {
  const at = new Date()
  at.setDate(at.getDate() + daysAhead)
  return `${String(at.getFullYear())}-${String(at.getMonth() + 1).padStart(2, '0')}-${String(at.getDate()).padStart(2, '0')}`
}

test('an admin freezes changes and a change planned in the freeze is marked', async ({
  page,
  signIn,
}) => {
  const stamp = String(Date.now())
  const freezeName = `棚卸しの凍結 ${stamp}`
  const day = localDay(5)

  await signIn('admin', 'changes')
  const panel = page.getByRole('region', { name: '変更の凍結期間' })
  await panel.getByLabel('名前').fill(freezeName)
  await panel.getByLabel('開始').fill(`${day}T10:00`)
  await panel.getByLabel('終了').fill(`${day}T12:00`)
  await panel.getByRole('button', { name: '凍結期間を追加' }).click()
  await expect(panel.getByText(freezeName)).toBeVisible()
  await signOut(page)

  await signIn('network.lead', 'portal/NET')
  await page.getByRole('link', { name: /構成の変更/ }).click()
  const summary = `凍結中の切り替え ${stamp}`
  await page.getByLabel('件名').fill(summary)
  await page.getByRole('button', { name: '送信' }).click()
  await expect(page).toHaveURL(/\/requests\/NET-\d+$/)
  const key = page.url().split('/').at(-1) ?? ''
  await page.goto(`queue/${key}`)
  const card = page.getByRole('region', { name: '変更', exact: true })
  await card.getByLabel('開始').fill(`${day}T11:00`)
  await card.getByLabel('終了').fill(`${day}T13:00`)
  await card.getByRole('button', { name: '保存', exact: true }).click()
  await expect(card.getByText(`凍結期間「${freezeName}」と重なっています`)).toBeVisible()

  await page.goto('changes')
  const entry = page.getByRole('listitem').filter({ hasText: summary })
  await expect(entry.getByText(`凍結期間「${freezeName}」と重なっています`)).toBeVisible()
  await expect(
    page.getByRole('region', { name: '変更の凍結期間' }).getByRole('button', { name: /削除/ }),
  ).toHaveCount(0)
  await signOut(page)

  await signIn('admin', 'changes')
  await page
    .getByRole('region', { name: '変更の凍結期間' })
    .getByRole('button', { name: `削除 ${freezeName}` })
    .click()
  await confirmIn(page, '削除')
  await expect(page.getByText(freezeName)).toHaveCount(0)
})
