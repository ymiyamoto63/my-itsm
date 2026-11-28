import { afterEach, describe, expect, it, vi } from 'vitest'
import { defineComponent, h } from 'vue'
import { flushPromises, mount } from '@vue/test-utils'
import { QueryClient, VueQueryPlugin } from '@tanstack/vue-query'
import { useCurrentUser, useSignIn, useSignOut } from '../current-user'

afterEach(() => {
  vi.unstubAllGlobals()
})

const admin = {
  id: '0193a1f2-7c4e-7b2a-9d1e-3f5a6b7c8d90',
  email: 'admin@example.com',
  displayName: '管理者 太郎',
  role: 'ADMIN',
}
const customer = {
  id: '0193a1f2-7c4e-7b2a-9d1e-3f5a6b7c8d91',
  email: 'customer@example.com',
  displayName: '顧客 一郎',
  role: 'CUSTOMER',
}

describe('switching users', () => {
  it('shows the new user wherever the current user is already on screen', async () => {
    vi.stubGlobal(
      'fetch',
      vi
        .fn<typeof fetch>()
        .mockResolvedValueOnce(Response.json(admin))
        .mockResolvedValueOnce(new Response(null, { status: 204 }))
        .mockResolvedValueOnce(new Response(null, { status: 204 }))
        .mockResolvedValueOnce(Response.json(customer)),
    )
    const queryClient = new QueryClient()
    queryClient.setQueryData(['requests', 'mine'], ['admin data'])
    const Header = defineComponent(() => {
      const { data } = useCurrentUser()
      const signIn = useSignIn()
      const signOut = useSignOut()
      return () => [
        h('p', data.value?.displayName ?? 'signed out'),
        h('button', {
          id: 'sign-out',
          onClick: () => {
            signOut.mutate()
          },
        }),
        h('button', {
          id: 'sign-in',
          onClick: () => {
            signIn.mutate({ email: 'customer@example.com', password: 'password' })
          },
        }),
      ]
    })
    const wrapper = mount(Header, { global: { plugins: [[VueQueryPlugin, { queryClient }]] } })
    await flushPromises()
    expect(wrapper.get('p').text()).toBe('管理者 太郎')

    await wrapper.get('#sign-out').trigger('click')
    await flushPromises()
    expect(wrapper.get('p').text()).toBe('signed out')
    expect(queryClient.getQueryData(['requests', 'mine'])).toBeUndefined()

    await wrapper.get('#sign-in').trigger('click')
    await flushPromises()
    expect(wrapper.get('p').text()).toBe('顧客 一郎')
  })
})
