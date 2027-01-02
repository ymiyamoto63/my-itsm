import { expect, statusMessage, test } from './fixtures'

test('an agent imports assets from a CSV file after fixing the rows it rejects', async ({
  page,
  signIn,
}) => {
  const stamp = String(Date.now())
  const header = '種類,名前,利用者,顧客企業,組織,機種,設置場所'
  const first = `ファイアウォール,FW-${stamp},,,サンプル商事,UTM-300,"東京本社, 3 階"`
  const csv = (rows: string[]) => ({
    name: 'assets.csv',
    mimeType: 'text/csv',
    buffer: Buffer.from(String.fromCodePoint(0xfeff) + [header, ...rows].join('\r\n') + '\r\n'),
  })

  await signIn('network.lead', 'assets')
  await page.getByRole('button', { name: 'CSV から取り込む' }).click()
  const panel = page.getByRole('region', { name: 'CSV から資産を取り込む' })
  await panel
    .getByLabel('CSV のファイル')
    .setInputFiles(
      csv([first, `無い種類,FW-${stamp}-2,,,,,`, `ファイアウォール,FW-${stamp},,,サンプル商事,,`]),
    )
  const problems = panel.getByRole('table', { name: '取り込めない行' })
  await expect(problems.getByRole('row')).toHaveCount(3)
  await expect(problems.getByRole('row').nth(1)).toContainText('3')
  await expect(problems.getByRole('row').nth(1)).toContainText('この名前の資産の種類がありません。')
  await expect(problems.getByRole('row').nth(2)).toContainText('4')
  await expect(problems.getByRole('row').nth(2)).toContainText('ファイルの前の行にあります。')
  await expect(panel.getByRole('button', { name: '取り込む' })).toBeDisabled()

  await panel.getByLabel('CSV のファイル').setInputFiles(csv([first]))
  await expect(panel.getByText('assets.csv の 1 行は、すべて取り込めます。')).toBeVisible()
  await panel.getByRole('button', { name: '取り込む' }).click()
  await expect(statusMessage(panel)).toHaveText('1 件の資産を取り込みました。')

  await page.getByRole('searchbox', { name: '資産を検索' }).fill(`FW-${stamp}`)
  await page.getByRole('button', { name: new RegExp(`FW-${stamp}`) }).click()
  await expect(page.getByRole('form', { name: `FW-${stamp}` }).getByLabel('設置場所')).toHaveValue(
    '東京本社, 3 階',
  )
})
