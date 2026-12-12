export const journeys = {
  async 'portal-request-reply'({ page, expect, step, save, signIn, signOut }) {
    const summary = `検証の依頼 ${Date.now()}`
    await signIn('customer', 'portal/NET')
    await step('お客様がネットワークのポータルを開いた')
    await page.getByRole('link', { name: /通信の障害/ }).click()
    await page.getByLabel('件名').fill(summary)
    await page.getByLabel('影響の大きさ').selectOption('自分だけ')
    await step('依頼のフォームに入力した')
    await page.getByRole('button', { name: '送信' }).click()
    await expect(page).toHaveURL(/\/requests\/NET-\d+$/)
    await expect(page.getByRole('heading', { name: summary })).toBeVisible()
    const key = page.url().split('/').at(-1)
    await step(`依頼 ${key} を受け付けた`)
    await signOut()

    await signIn('agent', 'queue')
    await page.getByText('未割り当ての依頼を見る', { exact: true }).click()
    await expect(page.getByRole('link', { name: new RegExp(summary) })).toBeVisible()
    await step('エージェントのキューに依頼が出た')
    await page.goto(`queue/${key}`)
    await page.getByRole('textbox', { name: '返信' }).fill('再起動をお試しください')
    await page.getByRole('button', { name: '返信する' }).click()
    await expect(page.getByRole('listitem').filter({ hasText: '再起動をお試しください' })).toBeVisible()
    await step('エージェントが返信した')
    save('request-as-agent.json', await (await page.request.get(`api/requests/${key}`)).json())
    await signOut()

    await signIn('customer', `requests/${key}`)
    await expect(page.getByText('再起動をお試しください')).toBeVisible()
    await step('お客様の依頼の画面に返信が出た')
  },
}
