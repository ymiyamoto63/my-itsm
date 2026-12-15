import { describe, expect, it } from 'vitest'
import { countOf, defaultSharing, myRequestsFilter } from '../my-requests'

const sales = { id: 'bbbbbbbb-0000-4000-8000-000000000001' }
const support = { id: 'bbbbbbbb-0000-4000-8000-000000000002' }
const elsewhere = { id: 'bbbbbbbb-0000-4000-8000-000000000003' }

describe('myRequestsFilter', () => {
  it('asks for the own requests without an organization', () => {
    expect(
      myRequestsFilter({ view: 'mine', organizationId: sales.id, progress: 'all', text: '' }),
    ).toEqual({ view: 'MINE', group: null, progress: 'ALL', text: '' })
  })

  it('asks for the requests of the chosen organization', () => {
    expect(
      myRequestsFilter({
        view: 'organization',
        organizationId: support.id,
        progress: 'open',
        text: '',
      }),
    ).toEqual({ view: 'ORGANIZATION', group: support.id, progress: 'OPEN', text: '' })
    expect(
      myRequestsFilter({ view: 'organization', organizationId: null, progress: 'done', text: '' }),
    ).toEqual({ view: 'ORGANIZATION', group: null, progress: 'DONE', text: '' })
  })

  it('sends at most ten words of the search', () => {
    const words = Array.from({ length: 12 }, (_, index) => `語${String(index)}`)
    expect(
      myRequestsFilter({
        view: 'mine',
        organizationId: null,
        progress: 'all',
        text: `  ${words.join('  ')} `,
      }).text,
    ).toBe(words.slice(0, 10).join(' '))
  })
})

describe('countOf', () => {
  it('reads the count of a group and zero for a group without requests', () => {
    const counts = {
      mine: 1,
      organization: 3,
      all: 3,
      open: 2,
      done: 1,
      groups: [{ id: sales.id, requests: 3 }],
    }
    expect(countOf(counts, sales.id)).toBe(3)
    expect(countOf(counts, support.id)).toBe(0)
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
