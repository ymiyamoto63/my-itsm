import { afterEach, describe, expect, it, vi } from 'vitest'
import { flushPromises, mount } from '@vue/test-utils'
import { QueryClient, VueQueryPlugin } from '@tanstack/vue-query'
import { createI18n } from 'vue-i18n'
import { assetMessages } from '../messages'
import AssetRelations from '../AssetRelations.vue'

afterEach(() => {
  vi.unstubAllGlobals()
})

const app = { id: '019a0000-0000-7000-8000-000000000001', name: 'APP', typeName: 'サーバー' }
const db = { id: '019a0000-0000-7000-8000-000000000002', name: 'DB', typeName: 'サーバー' }
const host = { id: '019a0000-0000-7000-8000-000000000003', name: 'HOST', typeName: 'サーバー' }

function mountRelations() {
  vi.stubGlobal(
    'fetch',
    vi.fn<typeof fetch>().mockImplementation(() =>
      Promise.resolve(
        Response.json([
          { id: '019a0000-0000-7000-8000-000000000010', kind: 'DEPENDS_ON', from: app, to: db },
          { id: '019a0000-0000-7000-8000-000000000011', kind: 'RUNS_ON', from: db, to: host },
        ]),
      ),
    ),
  )
  const queryClient = new QueryClient({ defaultOptions: { queries: { retry: false } } })
  return mount(AssetRelations, {
    props: { assetId: db.id },
    global: {
      plugins: [
        [VueQueryPlugin, { queryClient }],
        createI18n({ legacy: false, locale: 'ja', messages: { ja: assetMessages } }),
      ],
      stubs: { RouterLink: { template: '<a><slot /></a>' } },
    },
  })
}

describe('AssetRelations', () => {
  it('splits the relations into what the asset rests on and what rests on it', async () => {
    const wrapper = mountRelations()
    await flushPromises()

    expect(wrapper.get('[aria-label="依存先"]').text()).toContain('上で動く')
    expect(wrapper.get('[aria-label="依存先"]').text()).toContain('HOST')
    expect(wrapper.get('[aria-label="依存元"]').text()).toContain('依存される')
    expect(wrapper.get('[aria-label="依存元"]').text()).toContain('APP')
  })

  it('forgets what was typed when another asset opens', async () => {
    const wrapper = mountRelations()
    await flushPromises()
    await wrapper.get('input[type="search"]').setValue('VM')
    await wrapper.get('select').setValue('PART_OF')

    await wrapper.setProps({ assetId: host.id })
    await flushPromises()

    expect(wrapper.get<HTMLInputElement>('input[type="search"]').element.value).toBe('')
    expect(wrapper.get<HTMLSelectElement>('select').element.value).toBe('DEPENDS_ON')
  })
})
