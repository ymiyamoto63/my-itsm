import { expect, test } from './fixtures'

test('an agent works through the queue with the keyboard', async ({ page, signIn }) => {
  const stamp = String(Date.now())
  await signIn('agent', 'portal/NET')
  for (const order of ['1', '2']) {
    await page.goto('portal/NET')
    await page.getByRole('link', { name: /通信の障害/ }).click()
    await page.getByLabel('件名').fill(`キーで開く ${stamp} ${order}`)
    await page.getByLabel('影響の大きさ').selectOption('自分だけ')
    await page.getByRole('button', { name: '送信' }).click()
    await expect(page).toHaveURL(/\/requests\/NET-\d+$/)
  }

  await page.goto(`queue?view=custom&text=${stamp}`)
  await expect(page.getByRole('link', { name: `キーで開く ${stamp} 1` })).toBeVisible()
  await page.keyboard.press('j')
  await expect(page.getByRole('link', { name: `キーで開く ${stamp} 2` })).toBeFocused()
  await page.keyboard.press('j')
  await expect(page.getByRole('link', { name: `キーで開く ${stamp} 1` })).toBeFocused()
  await page.keyboard.press('k')
  await page.keyboard.press('Enter')
  await expect(
    page.getByRole('heading', { name: new RegExp(`キーで開く ${stamp} 2`) }),
  ).toBeVisible()

  await page.keyboard.press('j')
  await expect(
    page.getByRole('heading', { name: new RegExp(`キーで開く ${stamp} 1`) }),
  ).toBeVisible()
  await page.keyboard.press('a')
  await expect(page.getByRole('button', { name: '自分に割り当てる' })).toHaveCount(0)
  await page.keyboard.press('r')
  await expect(page.getByRole('textbox', { name: '返信' })).toBeFocused()
  await page.keyboard.type('j')
  await expect(
    page.getByRole('heading', { name: new RegExp(`キーで開く ${stamp} 1`) }),
  ).toBeVisible()

  await page.getByRole('heading', { name: new RegExp(`キーで開く ${stamp} 1`) }).click()
  await page.keyboard.press('?')
  const help = page.getByRole('dialog', { name: 'キーボードの操作' })
  await expect(help.getByText('自分に割り当てる')).toBeVisible()
  await help.getByRole('button', { name: '閉じる' }).click()
  await expect(help).toHaveCount(0)
})
