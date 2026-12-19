import { expect, signOut, statusMessage, test } from './fixtures'

test('an admin decides who hears about alerts nobody acknowledges', async ({ page, signIn }) => {
  await signIn('admin', 'alerts')
  await page.getByRole('combobox', { name: /^サービス/ }).selectOption('NET')
  const editor = page.getByRole('region', { name: 'エスカレーション' })
  await expect(editor.getByRole('button', { name: '保存' })).toBeVisible()
  const steps = editor.getByRole('list', { name: 'エスカレーションの手順' })
  while ((await editor.getByRole('button', { name: /^手順 \d+ を削除$/ }).count()) > 0) {
    await editor
      .getByRole('button', { name: /^手順 \d+ を削除$/ })
      .first()
      .click()
  }
  await expect(editor.getByText('エスカレーションの手順はありません。')).toBeVisible()

  await editor.getByRole('button', { name: '手順を加える' }).click()
  await editor.getByRole('button', { name: '手順を加える' }).click()
  await steps.getByLabel('何分後').nth(1).fill('10')
  await expect(editor.getByText('あとの手順ほど長く待つようにしてください。')).toBeVisible()
  await expect(editor.getByRole('button', { name: '保存' })).toBeDisabled()
  await steps.getByLabel('何分後').nth(1).fill('45')
  await steps.getByLabel('知らせる相手').nth(1).selectOption({ label: '決めた人' })
  await expect(editor.getByText('知らせる人を選んでください。', { exact: false })).toBeVisible()
  await steps.getByLabel('知らせる人').selectOption({ label: 'ネットワーク 責任者' })
  await editor.getByRole('button', { name: '保存' }).click()
  await expect(statusMessage(editor)).toHaveText('保存しました。')

  await page.reload()
  await page.getByRole('combobox', { name: /^サービス/ }).selectOption('NET')
  await expect(steps.getByLabel('何分後').nth(1)).toHaveValue('45')
  await expect(steps.getByLabel('知らせる人')).toHaveValue(/.+/)

  await page.goto('admin/audit-log')
  await expect(page.getByText('エスカレーションを変更').first()).toBeVisible()
})

test('agents see the escalation steps and only the lead of the department changes them', async ({
  page,
  signIn,
}) => {
  await signIn('network.lead', 'alerts')
  await page.getByRole('combobox', { name: /^サービス/ }).selectOption('NET')
  const editor = page.getByRole('region', { name: 'エスカレーション' })
  await expect(editor.getByRole('button', { name: '保存' })).toBeVisible()
  await signOut(page)

  await signIn('network.regular', 'alerts')
  await page.getByRole('combobox', { name: /^サービス/ }).selectOption('NET')
  await expect(editor).toBeVisible()
  await expect(editor.getByRole('combobox')).toHaveCount(0)
  await expect(editor.getByRole('button', { name: '保存' })).toHaveCount(0)
})
