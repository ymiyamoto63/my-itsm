import { describe, expect, it } from 'vitest'
import type { RequestType } from '@/features/platform/support-desk'
import { activeGroup, groupRequestTypes } from '../request-type-groups'

function type(name: string, group: string): RequestType {
  return {
    id: crypto.randomUUID(),
    name,
    description: '',
    group,
    workCategory: 'SERVICE_REQUEST',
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

  it('keeps the chosen group only while the support desk has it', () => {
    expect(activeGroup(groups, '機器')).toBe('機器')
    expect(activeGroup(groups, '')).toBe('')
    expect(activeGroup(groups, null)).toBeNull()
    expect(activeGroup(groups, '別のサポート窓口のグループ')).toBeNull()
  })
})
