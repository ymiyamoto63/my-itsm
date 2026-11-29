import { describe, expect, it } from 'vitest'
import { describeChange, describeValue } from '../audit-entry'

const t = (key: string, named?: Record<string, unknown>) =>
  named === undefined ? key : `${key}(${JSON.stringify(named)})`

describe('audit entries', () => {
  it('translates values that are codes and keeps the rest as written', () => {
    expect(describeValue('role', 'AGENT', t)).toBe('role.AGENT')
    expect(describeValue('active', 'false', t)).toBe('auditLog.values.active.false')
    expect(describeValue('customerSignUp', 'true', t)).toBe('auditLog.values.customerSignUp.true')
    expect(describeValue('color', 'GREEN', t)).toBe('projectAdmin.portal.colors.GREEN')
    expect(describeValue('workCategory', 'INCIDENT', t)).toBe('request.workCategory.INCIDENT')
    expect(describeValue('holidays', '3', t)).toBe('auditLog.values.holidays({"count":"3"})')
    expect(describeValue('name', 'IT ヘルプデスク', t)).toBe('IT ヘルプデスク')
    expect(describeValue('greeting', '', t)).toBe('auditLog.values.none')
  })

  it('leaves out the old value of something that did not exist before', () => {
    expect(describeChange({ field: 'role', before: '', after: 'CUSTOMER' }, t)).toEqual({
      field: 'auditLog.fields.role',
      before: null,
      after: 'role.CUSTOMER',
    })
    expect(describeChange({ field: 'address', before: 'a@example.com', after: '' }, t)).toEqual({
      field: 'auditLog.fields.address',
      before: 'a@example.com',
      after: 'auditLog.values.none',
    })
  })
})
