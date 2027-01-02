import { contractService, createService, expect, signOut, test } from './fixtures'
import { requirement } from './requirement'

test(
  'a reply reaches the customer only after another member approves it',
  requirement('I11'),
  async ({ page, signIn }) => {
    const name = `回答の承認 ${String(Date.now())}`
    const summary = `バックアップが失敗する ${String(Date.now())}`
    await signIn('admin')
    const key = await createService(page, name, 'クラウド部')
    await page.getByRole('button', { name: /リクエストタイプを追加/ }).click()
    await page.getByLabel('リクエストタイプ名').fill('質問')
    await page.getByRole('button', { name: '保存' }).click()
    await expect(page.getByRole('button', { name: /質問/ })).toBeVisible()
    await page.getByRole('button', { name: 'サービスを編集' }).click()
    await page
      .getByRole('checkbox', {
        name: 'お客様への回答を送る前に、主管部の責任者か社員の承認を求める',
      })
      .check()
    await page.getByRole('button', { name: '保存', exact: true }).first().click()
    await page.getByRole('link', { name: '概要' }).click()
    await expect(page.getByText('送る前に承認を求める')).toBeVisible()
    await contractService(page, name)
    await signOut(page)

    await signIn('customer', `portal/${key}`)
    await page.getByRole('link', { name: /質問/ }).click()
    await page.getByLabel('件名').fill(summary)
    await page.getByRole('button', { name: '送信' }).click()
    await expect(page.getByText(summary).first()).toBeVisible()
    await page.goto(`requests/${key}-1`)
    await expect(page.getByText(summary).first()).toBeVisible()
    await signOut(page)

    await signIn('cloud.lead', `queue/${key}-1`)
    await page.getByRole('textbox', { name: '返信' }).fill('ジョブを再実行してください')
    await page.getByRole('button', { name: '承認を依頼する' }).click()
    const reply = page.getByRole('article').filter({ hasText: 'ジョブを再実行してください' })
    await expect(reply.getByText('承認待ち', { exact: true })).toBeVisible()
    await signOut(page)

    await signIn('cloud.regular')
    await page.getByRole('link', { name: '承認', exact: true }).click()
    const held = page.getByRole('region', { name: '承認待ちの回答' })
    await held.getByRole('link', { name: new RegExp(summary) }).click()
    const review = page.getByRole('article').filter({ hasText: 'ジョブを再実行してください' })
    await review.getByRole('button', { name: '却下' }).click()
    await review.getByLabel('却下の理由').fill('手順の画面を添えてください')
    await review.getByRole('button', { name: '却下する' }).click()
    await expect(review.getByText('手順の画面を添えてください')).toBeVisible()
    await signOut(page)

    await signIn('cloud.lead', `queue/${key}-1`)
    const declined = page.getByRole('article').filter({ hasText: 'ジョブを再実行してください' })
    await declined.getByRole('button', { name: '編集' }).click()
    await page.getByLabel('コメントを編集').fill('管理画面からジョブを再実行してください')
    await page.getByRole('button', { name: '保存', exact: true }).click()
    await expect(
      page
        .getByRole('article')
        .filter({ hasText: '管理画面からジョブを再実行してください' })
        .getByText('承認待ち', { exact: true }),
    ).toBeVisible()
    await signOut(page)

    await signIn('cloud.regular', `queue/${key}-1`)
    const decision = page.waitForRequest(
      (request) => request.method() === 'POST' && request.url().endsWith('/approval'),
    )
    await page
      .getByRole('article')
      .filter({ hasText: '管理画面からジョブを再実行してください' })
      .getByRole('button', { name: '承認して送る' })
      .click()
    expect((await decision).postDataJSON()).toMatchObject({ editedAt: expect.any(String) })
    await expect(page.getByText('承認: クラウド 社員')).toBeVisible()
    await signOut(page)

    await signIn('customer', `requests/${key}-1`)
    await expect(page.getByText('管理画面からジョブを再実行してください')).toBeVisible()
  },
)
