import { expect, statusMessage, test } from './fixtures'
import { requirement } from './requirement'

test(
  'a staff member chooses to receive the morning digest and stops it',
  requirement(
    'R63-1-5',
    'スタッフはアカウント設定で、毎朝のまとめを受け取る時刻と含めるものを決め、止められる',
  ),
  async ({ page, signIn }) => {
    await signIn('cloud.regular', 'account')
    const card = page.getByRole('region', { name: '毎朝のまとめ' })
    await card.getByRole('checkbox', { name: '毎朝のまとめを受け取る' }).check()
    await card.getByLabel('送る時刻').fill('07:45')
    await card.getByRole('checkbox', { name: 'チームの未割り当て' }).uncheck()
    await card.getByRole('button', { name: '保存' }).click()
    await expect(statusMessage(card)).toHaveText('保存しました。')

    await page.reload()
    await expect(card.getByLabel('送る時刻')).toHaveValue('07:45')
    await expect(card.getByRole('checkbox', { name: 'チームの未割り当て' })).not.toBeChecked()
    await expect(card.getByRole('checkbox', { name: '自分の担当' })).toBeChecked()

    await card.getByRole('checkbox', { name: '毎朝のまとめを受け取る' }).uncheck()
    await card.getByRole('button', { name: '保存' }).click()
    await expect(statusMessage(card)).toHaveText('保存しました。')
    await page.reload()
    await expect(card.getByRole('checkbox', { name: '毎朝のまとめを受け取る' })).not.toBeChecked()
    await expect(card.getByLabel('送る時刻')).toHaveCount(0)
  },
)
