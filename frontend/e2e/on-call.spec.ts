import { expect, statusMessage, test } from './fixtures'

test('an admin sets up the on-call rotation and agents see who is on call', async ({
  page,
  signIn,
  browser,
}) => {
  await signIn('admin', '')
  await page
    .getByRole('navigation', { name: 'メインメニュー' })
    .getByRole('link', { name: '当番' })
    .click()
  await page.getByRole('combobox', { name: '主管部' }).selectOption({ label: 'ネットワーク部' })
  const editor = page.getByRole('form', { name: '当番表' })
  await expect(editor.getByRole('list', { name: 'メンバー (この順番で回ります)' })).toBeVisible()

  const overrides = editor.getByRole('list', { name: '一時的な交代' })
  while ((await overrides.getByRole('button', { name: '交代を消す' }).count()) > 0) {
    await overrides.getByRole('button', { name: '交代を消す' }).first().click()
  }
  const members = editor.getByRole('list', { name: 'メンバー (この順番で回ります)' })
  for (const name of ['エージェント 花子', '管理者 太郎']) {
    const remove = members.getByRole('button', { name: `${name} を外す` })
    if ((await remove.count()) > 0) await remove.click()
  }
  await expect(editor.getByText('メンバーを 1 人以上加えてください。')).toBeVisible()
  await editor.getByLabel('加える人を選ぶ', { exact: true }).selectOption({ label: '管理者 太郎' })
  await editor.getByRole('button', { name: 'メンバーを加える' }).click()
  await editor.getByLabel('最初の交代').fill('2026-01-01T09:00')
  await editor.getByRole('button', { name: '毎日' }).click()
  await editor.getByRole('button', { name: '保存' }).click()
  await expect(statusMessage(editor)).toHaveText('保存しました。')
  const now = page.getByRole('region', { name: 'いまの当番' })
  await expect(now).toContainText('管理者 太郎')

  await editor.getByRole('button', { name: '交代を加える' }).click()
  await overrides.getByLabel('代わる人').selectOption({ label: 'エージェント 花子' })
  await overrides.getByLabel('開始').fill('2020-01-01T00:00')
  await overrides.getByLabel('終了').fill('2099-01-01T00:00')
  await editor.getByRole('button', { name: '保存' }).click()
  await expect(now).toContainText('エージェント 花子')
  await expect(now).toContainText('交代')

  const agentContext = await browser.newContext()
  const agent = await agentContext.newPage()
  await agent.goto('on-call')
  await agent.getByLabel('メールアドレス').fill('agent@example.com')
  await agent.getByLabel('パスワード').fill('password')
  await agent.getByRole('button', { name: 'ログイン' }).click()
  await agent.getByRole('combobox', { name: '主管部' }).selectOption({ label: 'ネットワーク部' })
  await expect(agent.getByRole('region', { name: 'いまの当番' })).toContainText('エージェント 花子')
  await expect(agent.getByRole('form', { name: '当番表' })).toBeVisible()
  await agent.getByRole('combobox', { name: '主管部' }).selectOption({ label: 'クラウド部' })
  await expect(agent.getByRole('form', { name: '当番表' })).toHaveCount(0)
  await agentContext.close()
})
