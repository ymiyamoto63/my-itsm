import { describe, expect, it } from 'vitest'
import { QueryClient } from '@tanstack/vue-query'
import { createMemoryHistory } from 'vue-router'
import { currentUserQuery, type CurrentUser } from '@/features/platform/auth'
import { createAppRouter } from '../router'

const agent: CurrentUser = {
  id: '0193a1f2-7c4e-7b2a-9d1e-3f5a6b7c8d9e',
  email: 'agent@example.com',
  displayName: 'エージェント 花子',
  role: 'AGENT',
}

function routerFor(user: CurrentUser | null) {
  const queryClient = new QueryClient()
  queryClient.setQueryData(currentUserQuery.queryKey, user)
  return createAppRouter(queryClient, createMemoryHistory())
}

describe('router', () => {
  it('sends a signed-out visitor to the login page and remembers where they were going', async () => {
    const router = routerFor(null)

    await router.push('/?tab=mine')

    expect(router.currentRoute.value.name).toBe('sign-in')
    expect(router.currentRoute.value.query.redirect).toBe('/?tab=mine')
  })

  it('sends a signed-out visitor of the top page to the login page without a page to return to', async () => {
    const router = routerFor(null)

    await router.push('/')

    expect(router.currentRoute.value.name).toBe('sign-in')
    expect(router.currentRoute.value.query).toEqual({})
  })

  it('lets a signed-in user through', async () => {
    const router = routerFor(agent)

    await router.push('/')

    expect(router.currentRoute.value.name).toBe('home')
  })

  it('moves a signed-in agent away from the login page to their own work', async () => {
    const router = routerFor(agent)

    await router.push('/login')

    expect(router.currentRoute.value.name).toBe('my-work')
  })

  it('moves a signed-in customer away from the login page to the help center', async () => {
    const router = routerFor({ ...agent, role: 'CUSTOMER' })

    await router.push('/login')

    expect(router.currentRoute.value.name).toBe('home')
  })

  it('keeps customers out of the agent queue', async () => {
    const router = routerFor({ ...agent, role: 'CUSTOMER' })

    await router.push('/queue')

    expect(router.currentRoute.value.name).toBe('home')
  })

  it('keeps customers out of the functional spec', async () => {
    const router = routerFor({ ...agent, role: 'CUSTOMER' })

    await router.push('/functional-spec')

    expect(router.currentRoute.value.name).toBe('home')
  })

  it.each(['AGENT', 'ADMIN'] satisfies CurrentUser['role'][])(
    'lets %s open the functional spec',
    async (role) => {
      const router = routerFor({ ...agent, role })

      await router.push('/functional-spec')

      expect(router.currentRoute.value.name).toBe('functional-spec')
    },
  )

  it('lets agents open the queue', async () => {
    const router = routerFor(agent)

    await router.push('/queue?view=done')

    expect(router.currentRoute.value.name).toBe('queue')
  })
})
