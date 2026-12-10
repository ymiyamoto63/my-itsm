import { describe, expect, it } from 'vitest'
import type { Department, DepartmentRole } from '../api'
import { preferredDepartment } from '../department-choice'

function department(
  id: string,
  members: [string, DepartmentRole][],
  administersSystem = false,
): Department {
  return {
    id,
    name: id,
    administersSystem,
    portalUrl: null,
    members: members.map(([memberId, role]) => ({ id: memberId, displayName: memberId, role })),
  }
}

const cloud = department('cloud', [
  ['me', 'REGULAR'],
  ['admin', 'LEAD'],
])
const system = department('system', [['admin', 'LEAD']], true)
const departments = [
  cloud,
  department('network', [['me', 'LEAD']]),
  department('security', [['me', 'CONTRACT']]),
  system,
]

describe('preferredDepartment', () => {
  it('opens the department chosen last time while it still exists', () => {
    expect(preferredDepartment(departments, 'security', 'me')).toBe('security')
    expect(preferredDepartment(departments, 'gone', 'me')).toBe('network')
  })

  it('prefers the department I lead, then one I belong to, over the system department', () => {
    expect(preferredDepartment(departments, '', 'me')).toBe('network')
    expect(preferredDepartment([cloud], '', 'me')).toBe('cloud')
    expect(preferredDepartment([system, cloud], '', 'admin')).toBe('cloud')
  })

  it('falls back to the first department, or nothing when there is none', () => {
    expect(preferredDepartment(departments, '', 'stranger')).toBe('cloud')
    expect(preferredDepartment([], '', 'me')).toBe('')
  })
})
