import { afterEach, describe, expect, it, vi } from 'vitest'
import { flushPromises, mount } from '@vue/test-utils'
import { QueryClient, VueQueryPlugin } from '@tanstack/vue-query'
import { createI18n } from 'vue-i18n'
import { serviceCatalogMessages } from '../messages'
import ServiceForm from '../ServiceForm.vue'

afterEach(() => {
  vi.unstubAllGlobals()
})

const agent = { id: '019a0000-0000-7000-8000-000000000001', displayName: '担当 花子' }
const former = { id: '019a0000-0000-7000-8000-000000000002', displayName: '異動した 太郎' }

function mountForm(owner: { id: string; displayName: string } | null) {
  vi.stubGlobal(
    'fetch',
    vi
      .fn<typeof fetch>()
      .mockImplementation((input) =>
        Promise.resolve(
          Response.json(
            (input instanceof Request ? input.url : input.toString()).includes('/api/support-desks')
              ? []
              : [agent],
          ),
        ),
      ),
  )
  const queryClient = new QueryClient({ defaultOptions: { queries: { retry: false } } })
  return mount(ServiceForm, {
    props: {
      initial: {
        name: 'メール',
        description: '',
        tier: 'TIER_1',
        ownerId: owner?.id ?? null,
        supportDesk: null,
      },
      owner,
      takenNames: [],
      saving: false,
      error: null,
    },
    global: {
      plugins: [
        [VueQueryPlugin, { queryClient }],
        createI18n({ legacy: false, locale: 'ja', messages: { ja: serviceCatalogMessages } }),
      ],
    },
  })
}

describe('ServiceForm', () => {
  it('keeps an owner who is no longer staff so that saving leaves the owner as it was', async () => {
    const wrapper = mountForm(former)
    await flushPromises()

    const options = wrapper.findAll('#service-owner option').map((option) => option.text())
    expect(options).toEqual(['責任者なし', '担当 花子', '異動した 太郎 (スタッフではありません)'])
    await wrapper.find('form').trigger('submit')
    expect(wrapper.emitted('save')?.[0]?.[0]).toMatchObject({ ownerId: former.id })
  })

  it('lists only the staff when the owner is one of them', async () => {
    const wrapper = mountForm(agent)
    await flushPromises()

    expect(wrapper.findAll('#service-owner option').map((option) => option.text())).toEqual([
      '責任者なし',
      '担当 花子',
    ])
  })
})
