import { expect, test } from './fixtures'

test('the app runs only its own scripts, cannot be framed by another site and its files are not sniffed', async ({
  page,
}) => {
  const response = await page.goto('/')

  const headers = response?.headers() ?? {}
  expect(headers['x-frame-options']).toBe('DENY')
  const policy = Object.fromEntries(
    (headers['content-security-policy'] ?? '').split(';').map((directive) => {
      const [name = '', ...sources] = directive.trim().split(/\s+/u)
      return [name, sources]
    }),
  )
  expect(policy['script-src']).toEqual(["'self'"])
  expect(policy['object-src']).toEqual(["'none'"])
  expect(policy['base-uri']).toEqual(["'none'"])
  expect(policy['frame-ancestors']).toEqual(["'none'"])
  expect(headers['x-content-type-options']).toBe('nosniff')
  expect(headers['referrer-policy']).toBe('same-origin')
})
