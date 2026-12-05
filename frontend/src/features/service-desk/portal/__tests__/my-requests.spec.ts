import { describe, expect, it } from 'vitest'
import type { ServiceRequest, StatusCategory } from '@/features/service-desk/request'
import { defaultSharing, filterRequests, involves, type RequestFilter } from '../my-requests'

const me = 'aaaaaaaa-0000-4000-8000-000000000001'
const colleague = 'aaaaaaaa-0000-4000-8000-000000000002'
const stranger = 'aaaaaaaa-0000-4000-8000-000000000003'
const sales = {
  kind: 'ORGANIZATION' as const,
  id: 'bbbbbbbb-0000-4000-8000-000000000001',
  name: '営業部',
}
const support = {
  kind: 'ORGANIZATION' as const,
  id: 'bbbbbbbb-0000-4000-8000-000000000002',
  name: '総務部',
}
const elsewhere = {
  kind: 'ORGANIZATION' as const,
  id: 'bbbbbbbb-0000-4000-8000-000000000003',
  name: '経理部',
}
const company = {
  kind: 'COMPANY' as const,
  id: 'bbbbbbbb-0000-4000-8000-000000000004',
  name: 'サンプル商事',
}
const viewer = { id: me, groupIds: [sales.id, support.id, company.id] }

function request(
  key: string,
  options: {
    reporter?: string
    sharedWith?: ServiceRequest['sharedWith']
    participants?: string[]
    category?: StatusCategory
    summary?: string
  } = {},
): ServiceRequest {
  const person = (id: string) => ({ id, displayName: id === me ? '顧客 一郎' : '顧客 二郎' })
  return {
    key,
    supportDeskKey: 'IT',
    requestTypeName: '相談',
    workCategory: 'SERVICE_REQUEST',
    summary: options.summary ?? `${key} の依頼`,
    details: '',
    answers: [],
    status: {
      id: 'cccccccc-0000-4000-8000-000000000001',
      name: '状態',
      category: options.category ?? 'WAITING_FOR_SUPPORT',
    },
    nextStatuses: [],
    reporterActions: [],
    priority: 'MEDIUM',
    reporter: person(options.reporter ?? me),
    reporterOrganizations: [],
    assignee: null,
    team: null,
    sharedWith: options.sharedWith ?? null,
    participants: (options.participants ?? []).map(person),
    approval: null,
    problem: null,
    changePlan: null,
    labels: [],
    createdAt: '2026-12-01T00:00:00Z',
    updatedAt: '2026-12-01T00:00:00Z',
  }
}

const requests = [
  request('IT-1'),
  request('IT-2', { sharedWith: sales }),
  request('IT-3', { reporter: colleague, sharedWith: sales }),
  request('IT-4', { reporter: colleague, sharedWith: support, category: 'RESOLVED' }),
  request('IT-5', { reporter: colleague, participants: [me] }),
  request('IT-6', { reporter: stranger, participants: [me], sharedWith: elsewhere }),
]

function keys(filter: Partial<RequestFilter>): string[] {
  return filterRequests(
    requests,
    { view: 'mine', organizationId: null, progress: 'all', text: '', ...filter },
    viewer,
  ).map((shown) => shown.key)
}

describe('involves', () => {
  it('holds for the reporter and the participants', () => {
    expect(involves(request('IT-1'), me)).toBe(true)
    expect(involves(request('IT-5', { reporter: colleague, participants: [me] }), me)).toBe(true)
    expect(involves(request('IT-3', { reporter: colleague }), me)).toBe(false)
  })
})

describe('filterRequests', () => {
  it('shows what the viewer sent or takes part in as their own requests', () => {
    expect(keys({ view: 'mine' })).toEqual(['IT-1', 'IT-2', 'IT-5', 'IT-6'])
  })

  it('shows requests shared with the viewer organizations as the organization requests', () => {
    expect(keys({ view: 'organization' })).toEqual(['IT-2', 'IT-3', 'IT-4'])
    expect(keys({ view: 'organization', organizationId: support.id })).toEqual(['IT-4'])
  })

  it('shows requests shared with the whole company of the viewer', () => {
    const shared = [request('IT-7', { reporter: colleague, sharedWith: company })]
    const filter: RequestFilter = {
      view: 'organization',
      organizationId: company.id,
      progress: 'all',
      text: '',
    }
    expect(filterRequests(shared, filter, viewer).map((shown) => shown.key)).toEqual(['IT-7'])
    expect(
      filterRequests(shared, filter, { id: me, groupIds: [sales.id] }).map((shown) => shown.key),
    ).toEqual([])
  })

  it('ignores the organization outside the organization requests', () => {
    expect(keys({ view: 'mine', organizationId: support.id })).toEqual(keys({ view: 'mine' }))
  })

  it('narrows by progress', () => {
    expect(keys({ view: 'organization', progress: 'open' })).toEqual(['IT-2', 'IT-3'])
    expect(keys({ view: 'organization', progress: 'done' })).toEqual(['IT-4'])
  })

  it('matches every word against the key, summary, reporter and request type', () => {
    expect(keys({ view: 'organization', text: 'it-3' })).toEqual(['IT-3'])
    expect(keys({ view: 'organization', text: '二郎 ＩＴ-4' })).toEqual(['IT-4'])
    expect(keys({ view: 'organization', text: '相談 存在しない' })).toEqual([])
  })
})

describe('defaultSharing', () => {
  it('shares with the remembered organization while the viewer still belongs to it', () => {
    expect(defaultSharing([sales, support], support.id)).toBe(support.id)
    expect(defaultSharing([sales, support], elsewhere.id)).toBe(sales.id)
    expect(defaultSharing([sales, support], null)).toBe(sales.id)
  })

  it('keeps a request private when the viewer belongs to no organization', () => {
    expect(defaultSharing([], sales.id)).toBeNull()
  })
})
