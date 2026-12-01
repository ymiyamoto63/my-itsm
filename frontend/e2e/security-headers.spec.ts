import { expect, test } from './fixtures'

test('the app cannot be framed by another site and its files are not sniffed', async ({ page }) => {
  const response = await page.goto('/')

  const headers = response?.headers() ?? {}
  expect(headers['x-frame-options']).toBe('DENY')
  expect(headers['content-security-policy']).toBe("frame-ancestors 'none'")
  expect(headers['x-content-type-options']).toBe('nosniff')
  expect(headers['referrer-policy']).toBe('same-origin')
})
