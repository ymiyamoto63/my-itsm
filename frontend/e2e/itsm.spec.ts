import { expect, openSection, statusMessage, test } from './fixtures'
import { requirement } from './requirement'

test('an agent ties incidents to the problem behind them', async ({ page, signIn, browser }) => {
  const stamp = String(Date.now())
  const incidentSummary = `メールが送れない ${stamp}`
  const problemSummary = `メールサーバーが止まる原因 ${stamp}`

  await signIn('customer', 'portal/NET')
  await expect(page.getByRole('link', { name: /通信の障害/ })).toBeVisible()
  await expect(page.getByRole('link', { name: /問題の調査/ })).toHaveCount(0)
  await page.getByRole('link', { name: /通信の障害/ }).click()
  await page.getByLabel('件名').fill(incidentSummary)
  await page.getByLabel('影響の大きさ').selectOption('チーム全体')
  await page.getByRole('button', { name: '送信' }).click()
  await expect(page).toHaveURL(/\/requests\/NET-\d+$/)
  await expect(page.getByText('インシデント', { exact: true })).toHaveCount(0)
  const incident = page.url().split('/').at(-1) ?? ''

  const agentContext = await browser.newContext()
  const agent = await agentContext.newPage()
  await agent.goto('portal/NET')
  await agent.getByLabel('メールアドレス').fill('network.lead@example.com')
  await agent.getByLabel('パスワード').fill('password')
  await agent.getByRole('button', { name: 'ログイン' }).click()
  await agent.getByRole('link', { name: /問題の調査/ }).click()
  await agent.getByLabel('件名').fill(problemSummary)
  await agent.getByRole('button', { name: '送信' }).click()
  await expect(agent).toHaveURL(/\/requests\/NET-\d+$/)
  const problem = agent.url().split('/').at(-1) ?? ''

  await agent.goto(`queue?view=custom&itService=NET&workCategory=INCIDENT`)
  await agent.getByRole('link', { name: incidentSummary }).click()
  const links = agent.getByRole('region', { name: '関連する依頼' })
  await openSection(agent, '関連する依頼')
  await links.getByLabel('関係').selectOption({ label: '原因の問題 (問題を指定)' })
  await links.getByLabel('依頼のキー').fill(problem)
  await links.getByRole('button', { name: '関連付ける' }).click()
  await expect(links.getByText('原因の問題', { exact: true })).toBeVisible()

  await links.getByRole('link', { name: new RegExp(problem) }).click()
  await expect(agent).toHaveURL(new RegExp(`/queue/${problem}$`))
  await expect(links.getByText('この問題が原因のインシデント', { exact: true })).toBeVisible()
  await expect(links.getByRole('link', { name: new RegExp(incidentSummary) })).toBeVisible()

  const record = agent.getByRole('region', { name: '原因と回避策' })
  await record.getByLabel('根本原因').fill('メールサーバーのディスクがいっぱいになる')
  await record.getByLabel('既知のエラーにする').check()
  await expect(record.getByRole('button', { name: '保存' })).toBeDisabled()
  await record.getByLabel('回避策', { exact: true }).fill('古いログを消してから再起動する')
  await record.getByRole('button', { name: '保存', exact: true }).click()
  await expect(record.getByText('保存しました。')).toBeVisible()

  await agent.goto(`queue/${incident}`)
  const workaround = links.getByRole('note', { name: `問題 ${problem} の回避策` })
  await expect(workaround.getByText('既知のエラー')).toBeVisible()
  await expect(workaround.getByText('古いログを消してから再起動する')).toBeVisible()
  await agentContext.close()
})

test(
  'staff see only problem and change forms in the help center',
  requirement(
    'R72-1-5',
    'ヘルプセンターのサービスの画面では、管理者とエージェントには問題と変更のリクエストタイプだけが出る',
  ),
  async ({ page, signIn }) => {
    await signIn('network.lead', 'portal/NET')
    await expect(page.getByRole('link', { name: /問題の調査/ })).toBeVisible()
    await expect(page.getByRole('link', { name: /構成の変更/ })).toBeVisible()
    await expect(page.getByRole('link', { name: /通信の障害/ })).toHaveCount(0)
    await expect(page.getByRole('link', { name: /監視アカウントの申請/ })).toHaveCount(0)
  },
)

test(
  'an agent plans changes and sees where they overlap',
  requirement('R65-4-1'),
  async ({ page, signIn }) => {
    const stamp = String(Date.now())
    const tomorrow = new Date()
    tomorrow.setDate(tomorrow.getDate() + 1)
    const day = `${String(tomorrow.getFullYear())}-${String(tomorrow.getMonth() + 1).padStart(2, '0')}-${String(tomorrow.getDate()).padStart(2, '0')}`

    async function planChange(summary: string, risk: string, start: string, end: string) {
      await page.goto('portal/NET')
      await page.getByRole('link', { name: /構成の変更/ }).click()
      await page.getByLabel('件名').fill(summary)
      await page.getByRole('button', { name: '送信' }).click()
      await expect(page).toHaveURL(/\/requests\/NET-\d+$/)
      const key = page.url().split('/').at(-1) ?? ''
      await page.goto(`queue/${key}`)
      const card = page.getByRole('region', { name: '変更', exact: true })
      await card.getByLabel('リスク').selectOption({ label: risk })
      await card.getByLabel('開始').fill(`${day}T${start}`)
      await card.getByLabel('終了').fill(`${day}T${end}`)
      await card.getByRole('button', { name: '保存', exact: true }).click()
      await expect(statusMessage(card)).toHaveText('保存しました。')
      return key
    }

    await signIn('network.lead', 'portal/NET')
    const database = await planChange(`データベースの更新 ${stamp}`, 'リスク高', '01:00', '03:00')
    const network = await planChange(
      `ネットワークの切り替え ${stamp}`,
      'リスク低',
      '02:00',
      '04:00',
    )

    const card = page.getByRole('region', { name: '変更', exact: true })
    await expect(card.getByRole('link', { name: new RegExp(database) })).toBeVisible()
    await expect(page.getByText('変更の予定を決めました (リスク低)')).toBeVisible()

    await page.getByRole('link', { name: '変更の予定' }).click()
    await expect(page).toHaveURL(/\/changes$/)
    const entry = page.getByRole('listitem').filter({ hasText: `データベースの更新 ${stamp}` })
    await expect(entry.getByText('リスク高')).toBeVisible()
    await expect(entry.getByText(new RegExp(`${network}.*と重なっています`))).toBeVisible()

    await page.goto(`queue/${network}`)
    const record = page.getByRole('region', { name: '変更', exact: true })
    await record.getByLabel('変更の種類').selectOption({ label: '緊急の変更' })
    await record.getByLabel('切り戻し計画').fill('元の経路に戻す')
    await record.getByRole('button', { name: '保存', exact: true }).click()
    await expect(statusMessage(record)).toHaveText('保存しました。')
    await page.reload()
    await expect(record.getByLabel('変更の種類')).toHaveValue('EMERGENCY')
    await expect(record.getByLabel('切り戻し計画')).toHaveValue('元の経路に戻す')

    await expect(record.getByText('依頼を解決にすると、レビューを残せます。')).toBeVisible()
    await page.getByRole('button', { name: '解決済み', exact: true }).click()
    await record.getByLabel('結果').selectOption({ label: '一部失敗' })
    await expect(record.getByRole('button', { name: 'レビューを保存' })).toBeDisabled()
    await record.getByLabel('振り返り').fill('一部の拠点で切り戻した')
    await record.getByRole('button', { name: 'レビューを保存' }).click()
    await expect(statusMessage(record)).toHaveText('保存しました。')
    await page.reload()
    await expect(record.getByLabel('結果')).toHaveValue('PARTIAL')
    await expect(record.getByLabel('振り返り')).toHaveValue('一部の拠点で切り戻した')
  },
)

test('an agent finds a known error and the change that fixes it', async ({ page, signIn }) => {
  const stamp = String(Date.now())
  const word = `プリンタ停止${stamp}`

  async function raise(type: RegExp, summary: string) {
    await page.goto('portal/NET')
    await page.getByRole('link', { name: type }).click()
    await page.getByLabel('件名').fill(summary)
    await page.getByRole('button', { name: '送信' }).click()
    await expect(page).toHaveURL(/\/requests\/NET-\d+$/)
    return page.url().split('/').at(-1) ?? ''
  }

  await signIn('network.lead', 'portal/NET')
  const change = await raise(/構成の変更/, `プリンタのドライバを更新 ${stamp}`)
  const problem = await raise(/問題の調査/, `${word} の原因`)

  await page.goto(`queue/${problem}`)
  const record = page.getByRole('region', { name: '原因と回避策' })
  await record.getByLabel('根本原因').fill('古いドライバ')
  await record.getByLabel('回避策', { exact: true }).fill('印刷キューを消してから印刷し直す')
  await record.getByLabel('既知のエラーにする').check()
  await record.getByRole('button', { name: '保存', exact: true }).click()
  await expect(record.getByText('保存しました。')).toBeVisible()
  const links = page.getByRole('region', { name: '関連する依頼' })
  await openSection(page, '関連する依頼')
  await links.getByLabel('関係').selectOption({ label: '恒久対策の変更 (変更を指定)' })
  await links.getByLabel('依頼のキー').fill(change)
  await links.getByRole('button', { name: '関連付ける' }).click()
  await expect(links.getByText('恒久対策の変更', { exact: true })).toBeVisible()

  await page
    .getByRole('navigation', { name: 'メインメニュー' })
    .getByRole('link', { name: '既知のエラー' })
    .click()
  await expect(page.getByRole('heading', { name: '既知のエラー' })).toBeVisible()
  await page.getByRole('searchbox', { name: '件名・原因・回避策の語で探す' }).fill(word)
  const found = page.getByRole('listitem').filter({ hasText: problem })
  await expect(found.getByText('印刷キューを消してから印刷し直す')).toBeVisible()
  await found.getByRole('link', { name: new RegExp(`${change} プリンタのドライバを更新`) }).click()
  await expect(page).toHaveURL(new RegExp(`/queue/${change}$`))

  await page.goto('known-errors')
  await page
    .getByRole('searchbox', { name: '件名・原因・回避策の語で探す' })
    .fill(`${word} 見つからない語`)
  await expect(page.getByText('既知のエラーはありません。')).toBeVisible()
})
