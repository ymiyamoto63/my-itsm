import { createService, expect, statusMessage, test } from './fixtures'

test('an admin imports past inquiries of a service as closed records', async ({ page, signIn }) => {
  const stamp = String(Date.now())
  const header = '元の番号,件名,作成日時,完了日時,優先度,元の報告者,元の担当者,対応の記録'
  const csv = (rows: string[]) => ({
    name: 'past-requests.csv',
    mimeType: 'text/csv',
    buffer: Buffer.from(String.fromCodePoint(0xfeff) + [header, ...rows].join('\r\n') + '\r\n'),
  })
  const rows = [
    `OLD-${stamp}-2,プリンターが動かない,2024/05/10 10:00,2024/05/11 17:30,低,山田 太郎,佐藤,ドライバーを入れ直した`,
    `OLD-${stamp}-1,VPN に繋がらない,2024/04/01 09:30,,緊急,鈴木 花子,佐藤,`,
  ]

  await signIn('admin')
  const key = await createService(page, `移行の確認 ${stamp}`)
  await page.goto(`services/${key}?section=pastRequests`)
  const panel = page.getByRole('region', { name: '過去の問い合わせを取り込む' })

  await panel
    .getByLabel('CSV のファイル')
    .setInputFiles(csv([...rows, `OLD-${stamp}-3,逆の日時,2024/05/10,2024/05/01,,,,`]))
  const problems = panel.getByRole('table', { name: '取り込めない行' })
  await expect(problems.getByRole('row').nth(1)).toContainText('完了日時が作成日時より前です')
  await expect(panel.getByRole('button', { name: '取り込む' })).toBeDisabled()

  await panel.getByLabel('CSV のファイル').setInputFiles(csv(rows))
  const priorities = panel.getByRole('table', { name: '優先度の対応' })
  await expect(priorities.getByLabel('低')).toHaveValue('LOW')
  await expect(priorities.getByLabel('緊急')).toHaveValue('MEDIUM')
  await priorities.getByLabel('緊急').selectOption('最高')
  await expect(panel.getByText('past-requests.csv の 2 件を取り込めます。')).toBeVisible()
  await panel.getByRole('button', { name: '取り込む' }).click()
  await expect(statusMessage(panel)).toContainText('2 件の問い合わせを取り込みました。')

  await page.goto(`queue/${key}-1`)
  const origin = page.getByRole('region', { name: '旧システムの記録' })
  await expect(origin).toContainText(`OLD-${stamp}-1`)
  await expect(origin).toContainText('鈴木 花子')
  await expect(page.getByText('旧システムから移行').first()).toBeVisible()
  await expect(page.getByRole('radio', { name: '返信' })).toHaveCount(0)

  await page.goto(`queue/${key}-2`)
  await expect(page.getByText('ドライバーを入れ直した')).toBeVisible()
})
