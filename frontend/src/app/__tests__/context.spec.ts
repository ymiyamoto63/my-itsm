import { describe, expect, it } from 'vitest'
import { detectContext } from '../context'

function answering(status: number, body: unknown = null): typeof fetch {
  return () =>
    Promise.resolve(new Response(body === null ? null : JSON.stringify(body), { status }))
}

describe('detectContext', () => {
  it('opens the service desk inside a tenant', async () => {
    expect(await detectContext(answering(200, { kind: 'TENANT' }))).toBe('tenant')
  })

  it('opens the operator console where no tenant is chosen', async () => {
    expect(await detectContext(answering(200, { kind: 'PLATFORM' }))).toBe('platform')
  })

  it('explains an unknown or suspended tenant', async () => {
    expect(await detectContext(answering(404))).toBe('missing')
  })

  it('falls back to the service desk when the server cannot answer', async () => {
    expect(await detectContext(answering(502))).toBe('tenant')
    expect(await detectContext(() => Promise.reject(new TypeError('offline')))).toBe('tenant')
  })
})
