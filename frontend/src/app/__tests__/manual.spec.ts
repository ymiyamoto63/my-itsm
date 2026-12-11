import { describe, expect, it } from 'vitest'
import type { Role } from '@/features/platform/auth'
import { i18n } from '../i18n'
import { everywhereManual, manualFor } from '../manual'
import { manualMessages } from '../manual-messages'
import { navigationFor } from '../navigation'

const t = (key: string) => i18n.global.t(key)
const roles: Role[] = ['CUSTOMER', 'AGENT', 'ADMIN']

function manualRoutes(role: Role, query = '') {
  return manualFor(role, query).flatMap((group) => group.items.map((item) => item.route))
}

describe('manual', () => {
  it.each(roles)('explains to a %s every menu item it sees, in the menu order', (role) => {
    const menu = navigationFor(t, role, { approvals: 1 }, 'everywhere').flatMap((group) =>
      group.items.map((item) => item.route),
    )

    expect(manualRoutes(role)).toEqual(menu)
  })

  it('has a section for every menu item and none for anything else', () => {
    const routes = new Set(
      (['CUSTOMER', 'AGENT', 'ADMIN'] as const).flatMap((role) => manualRoutes(role)),
    )
    expect(Object.keys(manualMessages.manual.sections).sort()).toEqual([...routes].sort())
  })

  it('explains every menu item with a summary and steps', () => {
    const empty = (['CUSTOMER', 'ADMIN'] as const)
      .flatMap((role) => manualFor(role, ''))
      .flatMap((group) => group.items)
      .filter((item) => item.summary === '' || item.steps.length === 0 || item.steps.includes(''))
      .map((item) => item.route)

    expect(empty).toEqual([])
  })

  it('shows a customer the approvals even while none wait', () => {
    expect(manualRoutes('CUSTOMER')).toEqual([
      'home',
      'my-requests',
      'approvals',
      'my-contracts',
      'my-assets',
      'my-report',
      'service-status',
      'manual',
      'glossary',
    ])
  })

  it('keeps the admin settings out of the agent manual', () => {
    expect(manualRoutes('AGENT')).not.toContain('admin-users')
    expect(manualRoutes('ADMIN')).toContain('admin-users')
    expect(manualRoutes('AGENT')).toContain('services')
  })

  it('narrows the manual to the sections holding every searched word', () => {
    expect(manualRoutes('ADMIN', 'エスカレーション  当番')).toEqual(['alerts'])
    expect(manualRoutes('ADMIN', 'CSV')).toEqual([
      'queue',
      'assets',
      'services',
      'reports',
      'admin-organizations',
    ])
    expect(manualRoutes('ADMIN', 'まったく無関係な語')).toEqual([])
  })

  it('explains the features usable on every screen, found by search too', () => {
    expect(everywhereManual('').map((entry) => entry.feature)).toEqual([
      'assistant',
      'feedback',
      'theme',
    ])
    expect(
      everywhereManual('').every((entry) => entry.summary !== '' && entry.steps.length > 0),
    ).toBe(true)
    expect(everywhereManual('Ctrl+J').map((entry) => entry.label)).toEqual(['AI アシスタント'])
    expect(everywhereManual('エスカレーション')).toEqual([])
  })
})
