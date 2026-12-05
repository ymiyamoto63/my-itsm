import { describe, expect, it } from 'vitest'
import type { Role } from '@/features/platform/auth'
import { i18n } from '../i18n'
import { manualFor } from '../manual'
import { manualMessages } from '../manual-messages'
import { navigationFor } from '../navigation'

const t = (key: string) => i18n.global.t(key)
const roles: Role[] = ['CUSTOMER', 'AGENT', 'ADMIN']

function manualRoutes(role: Role, query = '') {
  return manualFor(role, query).flatMap((group) => group.items.map((item) => item.route))
}

describe('manual', () => {
  it.each(roles)('explains to a %s every menu item it sees, in the menu order', (role) => {
    const menu = navigationFor(t, role, 1).flatMap((group) => group.items.map((item) => item.route))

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
      'manual',
      'glossary',
    ])
  })

  it('keeps the admin settings out of the agent manual', () => {
    expect(manualRoutes('AGENT')).not.toContain('admin-support-desks')
    expect(manualRoutes('ADMIN')).toContain('admin-support-desks')
  })

  it('narrows the manual to the sections holding every searched word', () => {
    expect(manualRoutes('ADMIN', 'エスカレーション  当番')).toEqual(['alerts'])
    expect(manualRoutes('ADMIN', 'CSV')).toEqual(['queue', 'reports'])
    expect(manualRoutes('ADMIN', 'まったく無関係な語')).toEqual([])
  })
})
