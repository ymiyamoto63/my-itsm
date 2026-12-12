import { describe, expect, it } from 'vitest'
import { QueryClient } from '@tanstack/vue-query'
import { createMemoryHistory } from 'vue-router'
import type { Role } from '@/features/platform/auth'
import { i18n } from '../i18n'
import { navigationFor } from '../navigation'
import { createAppRouter } from '../router'

const t = (key: string) => i18n.global.t(key)
const routes = createAppRouter(new QueryClient(), createMemoryHistory()).getRoutes()
const roles: Role[] = ['CUSTOMER', 'AGENT', 'ADMIN']
const reachedFromElsewhere = [
  'account',
  'account-setup',
  'password-reset',
  'raise-on-behalf',
  'app-authorization',
]

function routeNames(role: Role, awaitingApprovals = 0) {
  return navigationFor(t, role, { approvals: awaitingApprovals }).flatMap((group) =>
    group.items.map((item) => item.route),
  )
}

describe('navigation', () => {
  it.each(roles)('shows a %s only the pages its role may open', (role) => {
    const refused = routeNames(role, 1).filter((name) => {
      const route = routes.find((candidate) => candidate.name === name)
      return (
        route === undefined || (route.meta.roles !== undefined && !route.meta.roles.includes(role))
      )
    })

    expect(refused).toEqual([])
  })

  it('lists every page that opens without parameters', () => {
    const listed: string[] = roles.flatMap((role) => routeNames(role))
    const missing = routes
      .filter((route) => route.meta.public !== true && !/:\w+(?![\w?])/.test(route.path))
      .map((route) => String(route.name))
      .filter((name) => !listed.includes(name) && !reachedFromElsewhere.includes(name))

    expect(missing).toEqual([])
  })

  it('keeps the customer menu short', () => {
    expect(routeNames('CUSTOMER')).toEqual([
      'home',
      'my-requests',
      'my-contracts',
      'my-assets',
      'my-report',
      'service-status',
      'manual',
      'glossary',
    ])
  })

  it('shows a customer the approvals only while some wait for them', () => {
    const groups = navigationFor(t, 'CUSTOMER', { approvals: 2 })
    const approvals = groups
      .flatMap((group) => group.items)
      .find((item) => item.route === 'approvals')

    expect(approvals?.badge).toBe(2)
  })

  it('shows staff the approvals even when none wait', () => {
    const approvals = navigationFor(t, 'AGENT', { approvals: 0 })
      .flatMap((group) => group.items)
      .find((item) => item.route === 'approvals')

    expect(approvals).toEqual({ route: 'approvals', label: '承認', icon: 'check' })
  })

  it('leaves the pages staff reach from the help center out of their sidebar', () => {
    expect(routeNames('AGENT')).not.toContain('my-requests')
    expect(routeNames('AGENT')).not.toContain('service-status')
    const everywhere = navigationFor(t, 'AGENT', { approvals: 0 }, 'everywhere').flatMap((group) =>
      group.items.map((item) => item.route),
    )
    expect(everywhere).toContain('my-requests')
    expect(everywhere).toContain('service-status')
  })

  it('counts the unassigned requests and the open alerts for staff', () => {
    const items = navigationFor(t, 'AGENT', { approvals: 0, unassigned: 4, openAlerts: 2 }).flatMap(
      (group) => group.items,
    )

    expect(items.find((item) => item.route === 'queue')?.badge).toBe(4)
    expect(items.find((item) => item.route === 'alerts')?.badge).toBe(2)
    expect(items.find((item) => item.route === 'approvals')?.badge).toBeUndefined()
  })

  it.each(['AGENT', 'ADMIN'] satisfies Role[])(
    'shows the functional spec to %s, a member of a department or an administrator',
    (role) => {
      expect(routeNames(role)).toContain('functional-spec')
    },
  )

  it('keeps the admin group from agents', () => {
    expect(navigationFor(t, 'AGENT', { approvals: 0 }).map((group) => group.label)).not.toContain(
      '管理',
    )
    expect(navigationFor(t, 'ADMIN', { approvals: 0 }).map((group) => group.label)).toContain(
      '管理',
    )
  })

  it('shows the announcements to agents who lead the department of a service', () => {
    const routes = (managesServices: boolean) =>
      navigationFor(t, 'AGENT', { approvals: 0, managesServices }).flatMap((group) =>
        group.items.map((item) => item.route),
      )
    expect(routes(false)).not.toContain('admin-announcements')
    expect(routes(true)).toContain('admin-announcements')
    expect(routes(true)).not.toContain('admin-users')
  })
})
