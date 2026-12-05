import { describe, expect, it } from 'vitest'
import { handlersOf, membersOf, type Department } from '../api'

const departments: Department[] = [
  {
    id: '00000000-0000-4000-8000-000000000001',
    name: 'システム管理部',
    administersSystem: true,
    members: [
      { id: 'admin', displayName: '管理 一郎', role: 'LEAD' },
      { id: 'helper', displayName: '回答 二郎', role: 'REGULAR' },
    ],
  },
  {
    id: '00000000-0000-4000-8000-000000000002',
    name: 'ネットワーク部',
    administersSystem: false,
    members: [
      { id: 'lead', displayName: '網 三郎', role: 'LEAD' },
      { id: 'contractor', displayName: '委託 四郎', role: 'CONTRACT' },
      { id: 'admin', displayName: '管理 一郎', role: 'REGULAR' },
    ],
  },
]
const network = '00000000-0000-4000-8000-000000000002'

describe('the staff of a support desk', () => {
  it('lists the members of its department for teams', () => {
    expect(membersOf(departments, network).map((person) => person.id)).toEqual([
      'contractor',
      'admin',
      'lead',
    ])
  })

  it('adds the admins to the members for who handles it', () => {
    expect(handlersOf(departments, network).map((person) => person.id)).toEqual([
      'contractor',
      'admin',
      'lead',
    ])
    expect(handlersOf(departments, null).map((person) => person.id)).toEqual(['admin'])
  })
})
