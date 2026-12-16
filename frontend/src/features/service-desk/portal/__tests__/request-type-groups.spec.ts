import { describe, expect, it } from 'vitest'
import type { RequestType, WorkCategory } from '@/features/platform/it-service'
import { activeGroup, groupRequestTypes, raisableBy } from '../request-type-groups'

function type(
  name: string,
  group: string,
  workCategory: WorkCategory = 'SERVICE_REQUEST',
): RequestType {
  return {
    id: crypto.randomUUID(),
    name,
    description: '',
    group,
    workCategory,
    standardChange: false,
    fields: [],
  }
}

describe('groupRequestTypes', () => {
  it('keeps groups in the order of their first request type and puts ungrouped ones last', () => {
    const groups = groupRequestTypes([
      type('相談', ''),
      type('PC の故障', '機器'),
      type('パスワード', 'アカウント'),
      type('プリンター', '機器'),
    ])

    expect(groups.map((group) => [group.name, group.types.map((member) => member.name)])).toEqual([
      ['機器', ['PC の故障', 'プリンター']],
      ['アカウント', ['パスワード']],
      ['', ['相談']],
    ])
  })

  it('returns one unnamed group when no request type has a group', () => {
    expect(groupRequestTypes([type('相談', '')]).map((group) => group.name)).toEqual([''])
    expect(groupRequestTypes([])).toEqual([])
  })
})

describe('activeGroup', () => {
  const groups = groupRequestTypes([type('PC の故障', '機器'), type('相談', '')])

  it('keeps the chosen group only while the service has it', () => {
    expect(activeGroup(groups, '機器')).toBe('機器')
    expect(activeGroup(groups, '')).toBe('')
    expect(activeGroup(groups, null)).toBeNull()
    expect(activeGroup(groups, '別のサービスのグループ')).toBeNull()
  })
})

describe('raisableBy', () => {
  const types = [
    type('障害', '', 'INCIDENT'),
    type('相談', '', 'SERVICE_REQUEST'),
    type('原因の調査', '', 'PROBLEM'),
    type('設定の変更', '', 'CHANGE'),
  ]
  const names = (raisable: RequestType[]) => raisable.map((raised) => raised.name)
  const everyType = names(types)
  const raisedByStaff = ['原因の調査', '設定の変更']

  it('offers staff only problems and changes and customers every type they see', () => {
    expect(names(raisableBy('AGENT', types))).toEqual(raisedByStaff)
    expect(names(raisableBy('ADMIN', types))).toEqual(raisedByStaff)
    expect(names(raisableBy('CUSTOMER', types))).toEqual(everyType)
    expect(names(raisableBy(undefined, types))).toEqual(everyType)
  })
})
