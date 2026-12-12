import { describe, expect, it } from 'vitest'
import {
  activeConditionCount,
  emptyFilter,
  filterFromQuery,
  filterToQuery,
  presetFilter,
  sameFilter,
  toSearchParams,
} from '../queue-filter'

describe('queue filter', () => {
  it('round-trips through the address', () => {
    const filter = {
      itServices: ['IT', 'GA'],
      requestTypes: ['b', 'a'],
      workCategories: ['PROBLEM' as const, 'INCIDENT' as const],
      statuses: ['IN_PROGRESS' as const],
      priorities: ['LOW' as const, 'HIGH' as const],
      assignees: { me: true, unassigned: true, users: ['u2', 'u1'] },
      teams: ['t2', 't1'],
      organizations: ['o2', 'o1'],
      plans: ['p2', 'p1'],
      sla: 'BREACHED' as const,
      labels: ['vpn', 'network'],
      text: ' VPN 障害 ',
      reporter: ' 経理部 ',
      createdWithinDays: 7,
      notUpdatedForDays: 3,
      order: 'ORGANIZATION' as const,
    }

    const query = filterToQuery(filter) as Record<string, string[]>

    expect(query).toEqual({
      itService: ['GA', 'IT'],
      requestType: ['a', 'b'],
      workCategory: ['INCIDENT', 'PROBLEM'],
      status: ['IN_PROGRESS'],
      priority: ['HIGH', 'LOW'],
      assignee: ['me', 'none', 'u1', 'u2'],
      team: ['t1', 't2'],
      organization: ['o1', 'o2'],
      plan: ['p1', 'p2'],
      sla: ['BREACHED'],
      label: ['network', 'vpn'],
      text: ['VPN 障害'],
      reporter: ['経理部'],
      createdWithinDays: ['7'],
      notUpdatedForDays: ['3'],
      order: ['ORGANIZATION'],
    })
    expect(sameFilter(filterFromQuery(query), filter)).toBe(true)
  })

  it('ignores values it does not know', () => {
    expect(
      filterFromQuery({
        status: ['DONE', 'CLOSED'],
        priority: 'URGENT',
        sla: 'LATE',
        workCategory: ['BUG', 'CHANGE'],
        itService: 'IT',
        text: '   ',
        createdWithinDays: '45',
        notUpdatedForDays: 'x',
        order: 'RANDOM',
      }),
    ).toEqual({
      ...emptyFilter(),
      itServices: ['IT'],
      workCategories: ['CHANGE'],
      statuses: ['CLOSED'],
    })
    expect(filterFromQuery({})).toEqual(emptyFilter())
  })

  it('asks the API with the same parameters the address uses', () => {
    expect(toSearchParams(presetFilter('MINE'))).toBe(
      'status=WAITING_FOR_SUPPORT&status=IN_PROGRESS&status=WAITING_FOR_CUSTOMER&status=WAITING_FOR_VENDOR&assignee=me',
    )
    expect(toSearchParams(presetFilter('UNASSIGNED'))).toContain('assignee=none')
    expect(toSearchParams(presetFilter('OPEN'))).not.toContain('assignee')
    expect(toSearchParams(presetFilter('DONE'))).toBe('status=RESOLVED&status=CLOSED')
    expect(toSearchParams(emptyFilter())).toBe('')
  })

  it('compares filters regardless of order', () => {
    expect(
      sameFilter(
        { ...emptyFilter(), statuses: ['CLOSED', 'RESOLVED'] },
        { ...emptyFilter(), statuses: ['RESOLVED', 'CLOSED'] },
      ),
    ).toBe(true)
    expect(sameFilter(presetFilter('OPEN'), presetFilter('MINE'))).toBe(false)
    expect(sameFilter({ ...emptyFilter(), text: ' vpn' }, { ...emptyFilter(), text: 'vpn ' })).toBe(
      true,
    )
    expect(sameFilter({ ...emptyFilter(), text: 'vpn' }, emptyFilter())).toBe(false)
  })

  it('counts each kind of condition once, leaving out the search words and the order', () => {
    expect(activeConditionCount(emptyFilter())).toBe(0)
    expect(activeConditionCount(presetFilter('MINE'))).toBe(2)
    expect(
      activeConditionCount({
        ...emptyFilter(),
        text: 'VPN',
        order: 'OLDEST',
        priorities: ['HIGH', 'HIGHEST'],
        sla: 'BREACHED',
        reporter: '顧客',
        createdWithinDays: 7,
        notUpdatedForDays: 3,
      }),
    ).toBe(5)
  })
})
