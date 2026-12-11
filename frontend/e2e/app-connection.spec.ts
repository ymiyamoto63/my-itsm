import { createHash, randomBytes } from 'node:crypto'
import { request } from '@playwright/test'
import { expect, openAccount, test, userMenu } from './fixtures'

const callback = 'http://127.0.0.1:9/callback'

test('an agent signs in through the app connection page and calls the MCP server', async ({
  page,
  browser,
  baseURL,
  signIn,
}) => {
  const stamp = String(Date.now())
  await signIn('admin', 'admin/users')
  await page.getByLabel('メールアドレス', { exact: true }).fill(`connect.${stamp}@example.com`)
  await page.getByLabel('表示名', { exact: true }).fill(`接続 ${stamp}`)
  await page.getByRole('button', { name: '招待する' }).click()
  const link = await page.getByLabel('招待のリンク').inputValue()

  const context = await browser.newContext()
  const user = await context.newPage()
  await user.goto(new URL(link).pathname)
  await user.getByLabel('新しいパスワード').fill('connect password')
  await user.getByLabel('もう一度入力').fill('connect password')
  await user.getByRole('button', { name: 'パスワードを決めてログイン' }).click()
  await expect(userMenu(user)).toBeVisible()

  const agent = await request.newContext({ baseURL })
  const unauthorized = await agent.post('api/mcp', { data: {} })
  expect(unauthorized.status()).toBe(401)
  expect(unauthorized.headers()['www-authenticate']).toContain(
    '/.well-known/oauth-protected-resource/api/mcp',
  )
  const server = (await (await agent.get('.well-known/oauth-authorization-server')).json()) as {
    authorization_endpoint: string
  }
  const registered = await agent.post('api/oauth/clients', {
    data: { client_name: `エージェント ${stamp}`, redirect_uris: [callback] },
  })
  expect(registered.status()).toBe(201)
  const { client_id: clientId } = (await registered.json()) as { client_id: string }

  const verifier = randomBytes(32).toString('base64url')
  const challenge = createHash('sha256').update(verifier).digest('base64url')
  await user.route(`${callback}**`, (route) => route.fulfill({ body: 'connected' }))
  const authorize = new URL(server.authorization_endpoint)
  authorize.search = new URLSearchParams({
    response_type: 'code',
    client_id: clientId,
    redirect_uri: callback,
    code_challenge: challenge,
    code_challenge_method: 'S256',
    state: stamp,
  }).toString()
  await user.goto(`${authorize.pathname}${authorize.search}`)
  await expect(user.getByRole('heading', { name: 'アプリの接続' })).toBeVisible()
  await expect(
    user.getByText(`エージェント ${stamp} にあなたのアカウントを使わせますか?`),
  ).toBeVisible()
  await expect(user.getByText('許可すると、トークンは 127.0.0.1 に渡ります。')).toBeVisible()
  await user.getByRole('button', { name: '許可する' }).click()
  await user.waitForURL(`${callback}?**`)
  const answer = new URL(user.url())
  expect(answer.searchParams.get('state')).toBe(stamp)

  const exchanged = await agent.post('api/oauth/token', {
    form: {
      grant_type: 'authorization_code',
      code: answer.searchParams.get('code') ?? '',
      client_id: clientId,
      redirect_uri: callback,
      code_verifier: verifier,
    },
  })
  expect(exchanged.status()).toBe(200)
  const { access_token: token } = (await exchanged.json()) as { access_token: string }
  const tools = await agent.post('api/mcp', {
    headers: { Authorization: `Bearer ${token}`, Accept: 'application/json, text/event-stream' },
    data: { jsonrpc: '2.0', id: 1, method: 'tools/list', params: {} },
  })
  expect(tools.status()).toBe(200)

  await user.goto('/')
  await openAccount(user)
  await expect(
    user.getByRole('region', { name: 'API トークン' }).getByText(`エージェント ${stamp}`),
  ).toBeVisible()

  await agent.dispose()
  await context.close()
})
