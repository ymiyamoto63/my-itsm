import { afterEach, describe, expect, it, vi } from 'vitest'
import { flushPromises, mount } from '@vue/test-utils'
import { QueryClient, VueQueryPlugin } from '@tanstack/vue-query'
import { createI18n } from 'vue-i18n'
import { authMessages } from '../messages'
import SignInForm from '../SignInForm.vue'

afterEach(() => {
  vi.unstubAllGlobals()
})

const user = {
  id: '0193a1f2-7c4e-7b2a-9d1e-3f5a6b7c8d9e',
  email: 'agent@example.com',
  displayName: 'エージェント 花子',
  role: 'AGENT',
}

function mountForm() {
  const queryClient = new QueryClient({ defaultOptions: { mutations: { retry: false } } })
  const wrapper = mount(SignInForm, {
    global: {
      plugins: [
        [VueQueryPlugin, { queryClient }],
        createI18n({ legacy: false, locale: 'ja', messages: { ja: authMessages } }),
      ],
    },
  })
  return { wrapper, queryClient }
}

async function fillAndSubmit(wrapper: ReturnType<typeof mountForm>['wrapper']) {
  await wrapper.get('#email').setValue('agent@example.com')
  await wrapper.get('#password').setValue('password')
  await wrapper.get('form').trigger('submit')
  await flushPromises()
}

describe('SignInForm', () => {
  it('signs in and stores the current user', async () => {
    const fetchMock = vi
      .fn<typeof fetch>()
      .mockResolvedValueOnce(new Response(null, { status: 204 }))
      .mockResolvedValueOnce(Response.json(user))
    vi.stubGlobal('fetch', fetchMock)
    const { wrapper, queryClient } = mountForm()

    await fillAndSubmit(wrapper)

    const [path, init] = fetchMock.mock.calls[0] ?? []
    expect(path).toBe('/api/auth/login')
    expect(init?.body).toEqual(
      new URLSearchParams({ email: 'agent@example.com', password: 'password' }),
    )
    expect(wrapper.emitted('signedIn')).toHaveLength(1)
    expect(queryClient.getQueryData(['current-user'])).toEqual(user)
  })

  it('explains rejected credentials', async () => {
    vi.stubGlobal(
      'fetch',
      vi.fn<typeof fetch>().mockResolvedValue(new Response(null, { status: 401 })),
    )
    const { wrapper } = mountForm()

    await fillAndSubmit(wrapper)

    expect(wrapper.get('[role="alert"]').text()).toBe(authMessages.auth.invalidCredentials)
    expect(wrapper.emitted('signedIn')).toBeUndefined()
  })

  it('explains that repeated failures stopped sign-ins for a while', async () => {
    vi.stubGlobal(
      'fetch',
      vi.fn<typeof fetch>().mockResolvedValue(new Response(null, { status: 429 })),
    )
    const { wrapper } = mountForm()

    await fillAndSubmit(wrapper)

    expect(wrapper.get('[role="alert"]').text()).toBe(authMessages.auth.tooManyAttempts)
    expect(wrapper.emitted('signedIn')).toBeUndefined()
  })

  it('shows a generic message when the server fails', async () => {
    vi.stubGlobal(
      'fetch',
      vi.fn<typeof fetch>().mockResolvedValue(new Response(null, { status: 503 })),
    )
    const { wrapper } = mountForm()

    await fillAndSubmit(wrapper)

    expect(wrapper.get('[role="alert"]').text()).toBe(authMessages.auth.unexpectedError)
  })
})
