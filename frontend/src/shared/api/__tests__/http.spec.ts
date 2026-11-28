import { afterEach, describe, expect, it, vi } from 'vitest'
import { z } from 'zod'
import { getJson, getOptionalJson, HttpError, post, sendJson } from '../http'

afterEach(() => {
  vi.unstubAllGlobals()
  document.cookie = 'XSRF-TOKEN=; expires=Thu, 01 Jan 1970 00:00:00 GMT'
})

function stubFetch(response: Response) {
  const fetchMock = vi.fn<typeof fetch>().mockResolvedValue(response)
  vi.stubGlobal('fetch', fetchMock)
  return fetchMock
}

function sentHeaders(fetchMock: ReturnType<typeof stubFetch>): Headers {
  return new Headers(fetchMock.mock.calls[0]?.[1]?.headers)
}

describe('http', () => {
  it('sends the CSRF cookie back as a header on writes', async () => {
    document.cookie = 'XSRF-TOKEN=abc%3D123'
    const fetchMock = stubFetch(new Response(null, { status: 204 }))

    await post('/api/auth/logout')

    expect(sentHeaders(fetchMock).get('X-XSRF-TOKEN')).toBe('abc=123')
  })

  it('does not send the CSRF header on reads', async () => {
    document.cookie = 'XSRF-TOKEN=abc'
    const fetchMock = stubFetch(Response.json({ id: 1 }))

    await getJson('/api/thing', z.object({ id: z.number() }))

    expect(sentHeaders(fetchMock).has('X-XSRF-TOKEN')).toBe(false)
  })

  it('throws HttpError with the status on a failed response', async () => {
    stubFetch(new Response(null, { status: 401 }))

    await expect(getJson('/api/thing', z.unknown())).rejects.toEqual(new HttpError(401))
  })

  it('reads no content as null', async () => {
    stubFetch(new Response(null, { status: 204 }))

    await expect(getOptionalJson('/api/thing', z.object({ id: z.number() }))).resolves.toBeNull()
  })

  it('rejects a response that does not match the schema', async () => {
    stubFetch(Response.json({ id: 'not a number' }))

    await expect(getJson('/api/thing', z.object({ id: z.number() }))).rejects.toThrow()
  })
})

describe('http errors', () => {
  afterEach(() => {
    vi.unstubAllGlobals()
  })

  it('carries the problem detail the server sent', async () => {
    vi.stubGlobal(
      'fetch',
      vi
        .fn<typeof fetch>()
        .mockResolvedValue(
          Response.json({ detail: 'project key is already used' }, { status: 409 }),
        ),
    )

    await expect(sendJson('POST', '/api/projects', {}, z.unknown())).rejects.toMatchObject({
      status: 409,
      detail: 'project key is already used',
    })
  })
})
