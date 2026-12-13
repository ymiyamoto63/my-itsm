import { afterEach, describe, expect, it, vi } from 'vitest'
import { serverReplier } from '../replier'

afterEach(() => {
  vi.unstubAllGlobals()
})

function streamOf(chunks: string[]) {
  const encoder = new TextEncoder()
  return new ReadableStream<Uint8Array>({
    start(controller) {
      chunks.forEach((chunk) => {
        controller.enqueue(encoder.encode(chunk))
      })
      controller.close()
    },
  })
}

function stubEvents(chunks: string[]) {
  const fetchMock = vi
    .fn<typeof fetch>()
    .mockResolvedValue(
      new Response(streamOf(chunks), { headers: { 'Content-Type': 'text/event-stream' } }),
    )
  vi.stubGlobal('fetch', fetchMock)
  return fetchMock
}

const question = {
  text: '手順は?',
  context: { kind: 'article', key: 'a1', itService: 'NET' },
  history: [{ from: 'USER', text: 'VPN' }],
} as const

describe('serverReplier', () => {
  it('streams the text, keeps the citations and sends the screen and the history', async () => {
    const fetchMock = stubEvents([
      'event:text\ndata:{"text":"証明書を"}\n\nevent:te',
      'xt\ndata:{"text":"入れ直す [1]"}\n\n',
      'event:citations\ndata:[{"n":1,"title":"VPN","path":"/portal/NET/articles/1"}]\n\nevent:done\ndata:\n\n',
    ])
    const partials: string[] = []

    const reply = await serverReplier({ ...question, history: [...question.history] }, (text) =>
      partials.push(text),
    )

    expect(partials).toEqual(['証明書を', '証明書を入れ直す [1]'])
    expect(reply).toEqual({
      kind: 'answer',
      text: '証明書を入れ直す [1]',
      citations: [{ n: 1, title: 'VPN', path: '/portal/NET/articles/1' }],
      proposals: [],
    })
    const init = fetchMock.mock.calls[0]?.[1]
    expect(new Headers(init?.headers).get('Accept')).toBe('text/event-stream')
    expect(JSON.parse(init?.body as string)).toEqual({
      history: [{ from: 'USER', text: 'VPN' }],
      text: '手順は?',
      context: { kind: 'ARTICLE', key: 'a1', itService: 'NET' },
    })
  })

  it('tells when no AI is connected, when it failed and when the stream broke off', async () => {
    stubEvents(['event:not-connected\ndata:\n\nevent:done\ndata:\n\n'])
    expect(await serverReplier({ text: 'VPN', context: null, history: [] }, vi.fn())).toEqual({
      kind: 'not-connected',
    })

    stubEvents(['event:text\ndata:{"text":"途中"}\n\nevent:failed\ndata:\n\n'])
    expect(await serverReplier({ text: 'VPN', context: null, history: [] }, vi.fn())).toEqual({
      kind: 'failed',
    })

    stubEvents(['event:text\ndata:{"text":"途中"}\n\n'])
    expect(await serverReplier({ text: 'VPN', context: null, history: [] }, vi.fn())).toEqual({
      kind: 'failed',
    })
  })

  it('tells the asker to wait when too many questions were sent', async () => {
    vi.stubGlobal(
      'fetch',
      vi.fn<typeof fetch>().mockResolvedValue(
        new Response(null, { status: 429, headers: { 'Retry-After': '3600' } }),
      ),
    )

    expect(await serverReplier({ text: 'VPN', context: null, history: [] }, vi.fn())).toEqual({
      kind: 'limited',
    })
  })

  it('keeps the proposals for the asker to confirm', async () => {
    const reply = {
      kind: 'REPLY',
      key: 'NET-3',
      summary: 'VPN が切れる',
      body: '直りました',
      internal: false,
      asStaff: false,
    }
    stubEvents([
      'event:text\ndata:{"text":"案です"}\n\n',
      `event:proposals\ndata:${JSON.stringify([reply])}\n\nevent:citations\ndata:[]\n\nevent:done\ndata:\n\n`,
    ])

    expect(await serverReplier({ text: '返信して', context: null, history: [] }, vi.fn())).toEqual({
      kind: 'answer',
      text: '案です',
      citations: [],
      proposals: [reply],
    })
  })
})
