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
  return navigationFor(t, role, awaitingApprovals).flatMap((group) =>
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
    const groups = navigationFor(t, 'CUSTOMER', 2)
    const approvals = groups
      .flatMap((group) => group.items)
      .find((item) => item.route === 'approvals')

    expect(approvals?.badge).toBe(2)
  })

  it('shows staff the approvals even when none wait', () => {
    const approvals = navigationFor(t, 'AGENT', 0)
      .flatMap((group) => group.items)
      .find((item) => item.route === 'approvals')

    expect(approvals).toEqual({ route: 'approvals', label: '承認', icon: 'check' })
  })

  it('keeps the admin group from agents', () => {
    expect(navigationFor(t, 'AGENT', 0).map((group) => group.label)).not.toContain('管理')
    expect(navigationFor(t, 'ADMIN', 0).map((group) => group.label)).toContain('管理')
  })
})
