import { describe, expect, it } from 'vitest'
import { describeChange, describeValue } from '../audit-entry'

const t = (key: string, named?: Record<string, unknown>) =>
  named === undefined ? key : `${key}(${JSON.stringify(named)})`

describe('audit entries', () => {
  it('translates values that are codes and keeps the rest as written', () => {
    expect(describeValue('role', 'AGENT', t)).toBe('role.AGENT')
    expect(describeValue('active', 'false', t)).toBe('auditLog.values.active.false')
    expect(describeValue('assistantEnabled', 'false', t)).toBe(
      'auditLog.values.assistantEnabled.false',
    )
    expect(describeValue('apiTokensRevoked', 'true', t)).toBe(
      'auditLog.values.apiTokensRevoked.true',
    )
    expect(describeValue('color', 'GREEN', t)).toBe('itServiceAdmin.portal.colors.GREEN')
    expect(describeValue('workCategory', 'INCIDENT', t)).toBe('request.workCategory.INCIDENT')
    expect(describeValue('holidays', '3', t)).toBe('auditLog.values.holidays({"count":"3"})')
    expect(describeValue('name', 'IT サービス', t)).toBe('IT サービス')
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

describe('audit entries of how requests are handled', () => {
  it('names an SLA goal by its metric and priority and shows the target as a duration', () => {
    expect(
      describeChange({ field: 'sla.初回応答 v1.0.HIGH', before: '60', after: '90' }, t),
    ).toEqual({
      field: 'auditLog.fields.sla({"metric":"初回応答 v1.0","priority":"request.priority.HIGH"})',
      before: 'auditLog.values.hours({"count":1})',
      after: 'auditLog.values.minutes({"count":90})',
    })
  })

  it('names notices, triggers and switches, and shortens a long body to its start', () => {
    expect(describeValue('notice', 'SUBMITTED', t)).toBe(
      'itServiceAdmin.notices.events.SUBMITTED.title',
    )
    expect(describeValue('trigger', 'REQUEST_CREATED', t)).toBe(
      'itServiceAdmin.automation.triggers.REQUEST_CREATED',
    )
    expect(describeValue('enabled', 'true', t)).toBe('auditLog.values.enabled.true')
    expect(describeValue('assignment', 'ROUND_ROBIN', t)).toBe('team.assignments.ROUND_ROBIN')
    expect(describeValue('body', '本文', t)).toBe('本文')
    expect(describeValue('body', '本文\n', t)).toBe('本文')
    expect(describeValue('body', '一行目\n二行目', t)).toBe('一行目…')
    expect(describeValue('body', 'あ'.repeat(41), t)).toBe(`${'あ'.repeat(40)}…`)
    expect(describeValue('body', 'あ'.repeat(40), t)).toBe('あ'.repeat(40))
  })

  it('shows the tier of a service by its name', () => {
    expect(describeValue('tier', 'TIER_1', t)).toBe('serviceCatalog.tiers.TIER_1')
  })

  it('shows the tone and the period of an announcement in local time', () => {
    expect(describeValue('tone', 'OUTAGE', t)).toBe('announcement.tones.OUTAGE')
    const period = describeValue('period', '2026-12-01T00:30:00Z 〜 ', t)
    expect(period).toMatch(/〜 $/)
    expect(period).not.toContain('2026-12-01T')
    expect(describeValue('period', '2026-12-01T00:30:00Z 〜 2026-12-02T00:30:00Z', t)).not.toMatch(
      /〜 $/,
    )
  })
})
