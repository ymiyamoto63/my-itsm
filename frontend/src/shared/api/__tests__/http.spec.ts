import { afterEach, describe, expect, it, vi } from 'vitest'
import { z } from 'zod'
import {
  getJson,
  getOptionalJson,
  HttpError,
  linkTo,
  parseServerEvents,
  sendFile,
  sendJson,
  signOut,
} from '../http'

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

    await signOut()

    expect(sentHeaders(fetchMock).get('X-XSRF-TOKEN')).toBe('abc=123')
  })

  it('sends a file as multipart form data with the CSRF header', async () => {
    document.cookie = 'XSRF-TOKEN=abc'
    const fetchMock = stubFetch(Response.json({ id: 'a' }))
    const file = new File(['hello'], 'hello.txt', { type: 'text/plain' })

    const saved = await sendFile('/api/attachments', 'file', file, z.object({ id: z.string() }))

    expect(saved).toEqual({ id: 'a' })
    const init = fetchMock.mock.calls[0]?.[1]
    expect(init?.method).toBe('POST')
    expect(init?.body).toBeInstanceOf(FormData)
    expect((init?.body as FormData).get('file')).toBe(file)
    expect(sentHeaders(fetchMock).get('X-XSRF-TOKEN')).toBe('abc')
    expect(sentHeaders(fetchMock).has('Content-Type')).toBe(false)
  })

  it('does not send the CSRF header on reads', async () => {
    document.cookie = 'XSRF-TOKEN=abc'
    const fetchMock = stubFetch(Response.json({ enabled: true }))

    await getJson('/api/assistant', z.object({ enabled: z.boolean() }))

    expect(sentHeaders(fetchMock).has('X-XSRF-TOKEN')).toBe(false)
  })

  it('throws HttpError with the status on a failed response', async () => {
    stubFetch(new Response(null, { status: 401 }))

    await expect(getJson('/api/assistant', z.unknown())).rejects.toEqual(new HttpError(401))
  })

  it('reads no content as null', async () => {
    stubFetch(new Response(null, { status: 204 }))

    await expect(
      getOptionalJson('/api/assistant', z.object({ enabled: z.boolean() })),
    ).resolves.toBeNull()
  })

  it('rejects a response that does not match the schema', async () => {
    stubFetch(Response.json({ enabled: 'yes' }))

    await expect(getJson('/api/assistant', z.object({ enabled: z.boolean() }))).rejects.toThrow()
  })
})

describe('API addresses', () => {
  it('fills the path parameters, encoded, and repeats a list in the query', () => {
    expect(
      linkTo('/api/services/{key}/report/export', {
        path: { key: 'A/B' },
        query: { from: '2026-01-01', to: undefined },
      }),
    ).toBe('/api/services/A%2FB/report/export?from=2026-01-01')
    expect(linkTo('/api/sla', { query: { requests: ['A-1', 'A-2'] } })).toBe(
      '/api/sla?requests=A-1&requests=A-2',
    )
    expect(linkTo('/api/announcements/current')).toBe('/api/announcements/current')
  })

  it('sends the filled address', async () => {
    const fetchMock = stubFetch(Response.json([]))

    await getJson('/api/tasks', z.array(z.unknown()), { query: { view: 'MINE' } })

    expect(fetchMock.mock.calls[0]?.[0]).toBe('/api/tasks?view=MINE')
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
          Response.json({ detail: 'itService key is already used' }, { status: 409 }),
        ),
    )

    await expect(
      sendJson(
        'POST',
        '/api/services',
        { key: 'NET', name: 'ネットワーク', description: '', departmentId: 'd' },
        z.unknown(),
      ),
    ).rejects.toMatchObject({
      status: 409,
      detail: 'itService key is already used',
    })
  })
})

describe('parseServerEvents', () => {
  it('splits complete events and keeps the unfinished rest', () => {
    expect(parseServerEvents('event: text\ndata: a\ndata: b\n\ndata:x\r\n\r\nevent: do')).toEqual({
      events: [
        { name: 'text', data: 'a\nb' },
        { name: 'message', data: 'x' },
      ],
      rest: 'event: do',
    })
  })
})
