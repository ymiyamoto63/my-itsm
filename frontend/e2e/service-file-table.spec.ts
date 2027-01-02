import type { Locator, Page } from '@playwright/test'
import { confirmIn, expect, test } from './fixtures'
import { requirement } from './requirement'

interface DroppedFile {
  name: string
  type: string
  text: string
}

async function dropFiles(page: Page, target: Locator, files: DroppedFile[]) {
  const transfer = await page.evaluateHandle((list) => {
    const data = new DataTransfer()
    for (const file of list) data.items.add(new File([file.text], file.name, { type: file.type }))
    return data
  }, files)
  await target.dispatchEvent('dragenter', { dataTransfer: transfer })
  await target.dispatchEvent('drop', { dataTransfer: transfer })
}

async function openNetworkFiles(page: Page) {
  await page
    .getByRole('navigation', { name: 'メインメニュー' })
    .getByRole('link', { name: '配布ファイル' })
    .click()
  await expect(page.getByRole('heading', { name: '配布ファイル', level: 1 })).toBeVisible()
  await page
    .getByRole('navigation', { name: 'サービス' })
    .getByRole('link', { name: 'ネットワーク', exact: true })
    .click()
  await expect(page).toHaveURL(/\/service-files\/NET$/)
  return page.getByRole('region', { name: '配布ファイル', exact: true })
}

async function addStaffFiles(files: Locator, chosen: { name: string; text: string }[]) {
  await files.getByRole('button', { name: 'ファイルを追加' }).click()
  await files.getByLabel('ファイル', { exact: true }).setInputFiles(
    chosen.map((file) => ({
      name: file.name,
      mimeType: 'text/plain',
      buffer: Buffer.from(file.text),
    })),
  )
  await files.getByRole('radio', { name: 'スタッフだけ' }).check()
  await files.getByRole('button', { name: `${String(chosen.length)} 件を登録する` }).click()
  await expect(files.getByRole('form', { name: 'ファイルを配る' })).toHaveCount(0)
}

async function deleteFile(page: Page, files: Locator, title: string) {
  await files.getByRole('button', { name: `${title} を削除` }).click()
  await confirmIn(page, '削除')
  await expect(files.getByRole('cell', { name: title, exact: true })).toHaveCount(0)
}

test(
  'staff open the files of their service from the menu and drop several files with their own titles',
  requirement(
    'R64-1-2',
    '配布ファイルはメニューから開け、複数のファイルをドロップするか選ぶかして、ファイルごとに題名を付けて一度に登録できる',
  ),
  async ({ page, signIn }) => {
    const stamp = String(Date.now())
    await signIn('network.lead')
    const files = await openNetworkFiles(page)
    await files.getByRole('button', { name: 'ファイルを追加' }).click()
    const form = files.getByRole('form', { name: 'ファイルを配る' })
    await expect(form.getByText('ファイルを選択', { exact: true })).toHaveCSS('cursor', 'pointer')

    await dropFiles(page, form.getByText('ここにファイルをドロップ'), [
      { name: `vlan-${stamp}.txt`, type: 'text/plain', text: 'VLAN の一覧' },
      { name: `wan-${stamp}.txt`, type: 'text/plain', text: 'WAN の構成' },
    ])
    await form
      .getByLabel('ファイル', { exact: true })
      .setInputFiles([
        { name: `extra-${stamp}.txt`, mimeType: 'text/plain', buffer: Buffer.from('外す') },
      ])
    const chosen = form.getByRole('table', { name: '追加するファイル' })
    await expect(chosen.getByRole('row')).toHaveCount(4)
    await expect(chosen.getByLabel(`wan-${stamp}.txt の題名`)).toHaveValue(`wan-${stamp}`)
    await chosen.getByRole('button', { name: `extra-${stamp}.txt を外す` }).click()
    await expect(chosen.getByRole('row')).toHaveCount(3)
    await chosen.getByLabel(`vlan-${stamp}.txt の題名`).fill(`VLAN の台帳 ${stamp}`)
    await form.getByRole('radio', { name: 'スタッフだけ' }).check()
    await form.getByRole('button', { name: '2 件を登録する' }).click()

    await expect(form).toHaveCount(0)
    const list = files.getByRole('table', { name: '配布ファイルの一覧' })
    await expect(list.getByRole('row').filter({ hasText: stamp })).toHaveCount(2)
    await expect(
      list.getByRole('cell', { name: `VLAN の台帳 ${stamp}`, exact: true }),
    ).toBeVisible()
    await expect(list.getByRole('cell', { name: `wan-${stamp}`, exact: true })).toBeVisible()

    await deleteFile(page, files, `VLAN の台帳 ${stamp}`)
    await deleteFile(page, files, `wan-${stamp}`)
  },
)

test(
  'the files are a table that sorts by each column',
  requirement(
    'R64-1-3',
    '配布ファイルの一覧は表で、列の見出しを押すとその列で並べ替え、もう一度押すと逆の順にする',
  ),
  async ({ page, signIn }) => {
    const stamp = String(Date.now())
    await signIn('network.lead')
    const files = await openNetworkFiles(page)
    await addStaffFiles(files, [
      { name: `b-${stamp}.txt`, text: '1234567890' },
      { name: `c-${stamp}.txt`, text: '1' },
      { name: `a-${stamp}.txt`, text: '12345' },
    ])
    const list = files.getByRole('table', { name: '配布ファイルの一覧' })
    const rows = list.getByRole('row').filter({ hasText: stamp })
    await expect(rows).toHaveCount(3)
    const firstCells = rows.locator('td:first-child')

    const byTitle = list.getByRole('columnheader', { name: '題名' })
    await byTitle.getByRole('button').click()
    await expect(byTitle).toHaveAttribute('aria-sort', 'ascending')
    await expect(firstCells).toHaveText([`a-${stamp}`, `b-${stamp}`, `c-${stamp}`])
    await byTitle.getByRole('button').click()
    await expect(byTitle).toHaveAttribute('aria-sort', 'descending')
    await expect(firstCells).toHaveText([`c-${stamp}`, `b-${stamp}`, `a-${stamp}`])

    const bySize = list.getByRole('columnheader', { name: '大きさ' })
    await bySize.getByRole('button').click()
    await expect(bySize).toHaveAttribute('aria-sort', 'ascending')
    await expect(byTitle).not.toHaveAttribute('aria-sort')
    await expect(firstCells).toHaveText([`c-${stamp}`, `a-${stamp}`, `b-${stamp}`])

    for (const name of ['a', 'b', 'c']) await deleteFile(page, files, `${name}-${stamp}`)
  },
)

test(
  'readers preview a file beside the list and download any file',
  requirement(
    'R64-1-4',
    'ブラウザで表示できる配布ファイルはプレビューのボタンで一覧の右のペインに表示し、どのファイルもダウンロードのボタンで保存できる',
  ),
  async ({ page, signIn }) => {
    const stamp = String(Date.now())
    await signIn('network.lead')
    const files = await openNetworkFiles(page)
    const title = 'VPN クライアントの設定例'

    await files.getByRole('button', { name: `${title} をプレビュー` }).click()
    const pane = files.getByRole('region', { name: `${title} のプレビュー` })
    await expect(pane.getByRole('heading', { name: title })).toBeFocused()
    await expect(pane.frameLocator('iframe').locator('body')).not.toBeEmpty()
    const list = await files
      .getByRole('table', { name: '配布ファイルの一覧' })
      .locator('..')
      .boundingBox()
    const preview = await pane.boundingBox()
    expect(preview?.x ?? 0).toBeGreaterThanOrEqual((list?.x ?? 0) + (list?.width ?? 0))

    const downloading = page.waitForEvent('download')
    await pane.getByRole('link', { name: `${title} をダウンロード` }).click()
    expect((await downloading).suggestedFilename()).toBe('vpn-client-settings.txt')
    await pane.getByRole('button', { name: 'プレビューを閉じる' }).click()
    await expect(pane).toHaveCount(0)

    const sheet = `ledger-${stamp}`
    await files.getByRole('button', { name: 'ファイルを追加' }).click()
    await files.getByLabel('ファイル', { exact: true }).setInputFiles({
      name: `${sheet}.xlsx`,
      mimeType: 'application/vnd.openxmlformats-officedocument.spreadsheetml.sheet',
      buffer: Buffer.from('xlsx'),
    })
    await files.getByRole('radio', { name: 'スタッフだけ' }).check()
    await files.getByRole('button', { name: '1 件を登録する' }).click()
    await expect(files.getByRole('button', { name: `${sheet} を削除` })).toBeVisible()
    await expect(files.getByRole('button', { name: `${sheet} をプレビュー` })).toHaveCount(0)
    const saved = page.waitForEvent('download')
    await files.getByRole('link', { name: `${sheet} をダウンロード` }).click()
    expect((await saved).suggestedFilename()).toBe(`${sheet}.xlsx`)
    await deleteFile(page, files, sheet)
  },
)

test(
  'staff give each file a kind and sort the list by it',
  requirement(
    'R64-2-2',
    '配布ファイルの種別はファイルごとに選べ、名前から推した種別が初めから入り、一覧の種別の列で並べ替えられる',
  ),
  async ({ page, signIn }) => {
    const stamp = String(Date.now())
    await signIn('network.lead')
    const files = await openNetworkFiles(page)
    await files.getByRole('button', { name: 'ファイルを追加' }).click()
    const form = files.getByRole('form', { name: 'ファイルを配る' })
    await form.getByLabel('ファイル', { exact: true }).setInputFiles([
      { name: `日報-${stamp}.txt`, mimeType: 'text/plain', buffer: Buffer.from('日報') },
      { name: `ledger-${stamp}.txt`, mimeType: 'text/plain', buffer: Buffer.from('台帳') },
    ])
    await expect(form.getByLabel(`日報-${stamp}.txt の種別`)).toHaveValue('DAILY_REPORT')
    await expect(form.getByLabel(`ledger-${stamp}.txt の種別`)).toHaveValue('OTHER')
    await form.getByLabel(`ledger-${stamp}.txt の種別`).selectOption({ label: 'マニュアル' })
    await form.getByRole('radio', { name: 'スタッフだけ' }).check()
    await form.getByRole('button', { name: '2 件を登録する' }).click()
    await expect(form).toHaveCount(0)

    const list = files.getByRole('table', { name: '配布ファイルの一覧' })
    const rows = list.getByRole('row').filter({ hasText: stamp })
    await expect(rows.filter({ hasText: `ledger-${stamp}` })).toContainText('マニュアル')
    await expect(rows.filter({ hasText: `日報-${stamp}` })).toContainText('日次レポート')
    const byKind = list.getByRole('columnheader', { name: '種別' })
    await byKind.getByRole('button').click()
    await expect(byKind).toHaveAttribute('aria-sort', 'ascending')
    await expect(rows.locator('td:first-child')).toHaveText([`日報-${stamp}`, `ledger-${stamp}`])

    await deleteFile(page, files, `日報-${stamp}`)
    await deleteFile(page, files, `ledger-${stamp}`)
  },
)
