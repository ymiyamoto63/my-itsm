import { afterEach, describe, expect, it, vi } from 'vitest'
import { editsOf, serverProposalSender } from '../proposals'
import type { Proposal } from '../replier'

afterEach(() => {
  vi.unstubAllGlobals()
})

function stubResponse(body: unknown) {
  const fetchMock = vi
    .fn<typeof fetch>()
    .mockResolvedValue(
      new Response(JSON.stringify(body), { headers: { 'Content-Type': 'application/json' } }),
    )
  vi.stubGlobal('fetch', fetchMock)
  return fetchMock
}

function sent(fetchMock: ReturnType<typeof stubResponse>) {
  const [url, init] = fetchMock.mock.calls[0] ?? []
  return { url, method: init?.method, body: JSON.parse(init?.body as string) as unknown }
}

const request: Proposal = {
  kind: 'REQUEST',
  itService: 'NET',
  itServiceName: 'ネットワーク',
  requestTypeId: 't1',
  requestTypeName: '機器の故障',
  summary: 'プリンターが動かない',
  details: '3 階',
  answers: [{ fieldId: 'f1', label: '機器', value: 'プリンター' }],
}

const reply: Proposal = {
  kind: 'REPLY',
  key: 'NET-3',
  summary: 'VPN が切れる',
  body: '再起動しました',
  internal: false,
  asStaff: false,
}

describe('serverProposalSender', () => {
  it('raises the request through the portal API with the answers of the form', async () => {
    const fetchMock = stubResponse({ key: 'NET-9' })

    const key = await serverProposalSender(request, {
      summary: '印刷しない',
      details: '2 階',
      body: '',
    })

    expect(key).toBe('NET-9')
    expect(sent(fetchMock)).toEqual({
      url: '/api/services/NET/requests',
      method: 'POST',
      body: {
        requestTypeId: 't1',
        summary: '印刷しない',
        details: '2 階',
        answers: { f1: 'プリンター' },
        sharedWith: null,
        attachmentIds: [],
        assetIds: [],
      },
    })
  })

  it('replies as the reporter and comments as staff', async () => {
    const asReporter = stubResponse({ at: '2026-12-08T00:00:00Z' })
    expect(await serverProposalSender(reply, editsOf({ ...reply, body: '直りました' }))).toBe(
      'NET-3',
    )
    expect(sent(asReporter)).toEqual({
      url: '/api/requests/NET-3/replies',
      method: 'POST',
      body: { body: '直りました', attachmentIds: [] },
    })

    const asStaff = stubResponse({ at: '2026-12-08T00:00:00Z' })
    await serverProposalSender({ ...reply, internal: true, asStaff: true }, editsOf(reply))
    expect(sent(asStaff)).toEqual({
      url: '/api/requests/NET-3/comments',
      method: 'POST',
      body: { body: '再起動しました', internal: true, attachmentIds: [], mentionIds: [] },
    })
  })

  it('starts the edits from the proposal', () => {
    expect(editsOf(request)).toEqual({ summary: 'プリンターが動かない', details: '3 階', body: '' })
  })
})
