import { afterEach, describe, expect, it, vi } from 'vitest'
import { flushPromises, mount } from '@vue/test-utils'
import { QueryClient, VueQueryPlugin } from '@tanstack/vue-query'
import { createI18n } from 'vue-i18n'
import { serviceCatalogMessages } from '../messages'
import ServiceForm from '../ServiceForm.vue'

afterEach(() => {
  vi.unstubAllGlobals()
})

const desk = (id: string, key: string, name: string) => ({
  id,
  key,
  name,
  description: '',
  departmentId: null,
  portal: { greeting: '', color: 'BLUE' },
})
const desks = [
  desk('019a0000-0000-7000-8000-000000000001', 'NET', 'ネットワーク'),
  desk('019a0000-0000-7000-8000-000000000002', 'CLD', 'クラウド'),
]

function mountForm(supportDeskKeys: string[] | null) {
  vi.stubGlobal(
    'fetch',
    vi.fn<typeof fetch>().mockImplementation(() => Promise.resolve(Response.json(desks))),
  )
  const queryClient = new QueryClient({ defaultOptions: { queries: { retry: false } } })
  return mount(ServiceForm, {
    props: {
      initial: { name: 'メール', description: '', tier: 'TIER_1', supportDesk: null },
      supportDeskKeys,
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

function options(wrapper: ReturnType<typeof mountForm>) {
  return wrapper.findAll('#service-support-desk option').map((option) => option.text())
}

describe('ServiceForm', () => {
  it('lets an admin choose any support desk or none', async () => {
    const wrapper = mountForm(null)
    await flushPromises()

    expect(options(wrapper)).toEqual(['受け付けるサポート窓口なし', 'ネットワーク', 'クラウド'])
  })

  it('lets a lead choose only the support desks of the departments they lead', async () => {
    const wrapper = mountForm(['CLD'])
    await flushPromises()

    expect(options(wrapper)).toEqual(['クラウド'])
    await wrapper.find('form').trigger('submit')
    expect(wrapper.emitted('save')).toBeUndefined()
    await wrapper.find('#service-support-desk').setValue('CLD')
    await wrapper.find('form').trigger('submit')
    expect(wrapper.emitted('save')?.[0]?.[0]).toMatchObject({ supportDesk: 'CLD' })
  })
})
