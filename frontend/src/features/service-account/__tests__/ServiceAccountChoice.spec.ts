import { afterEach, describe, expect, it, vi } from 'vitest'
import { flushPromises, mount } from '@vue/test-utils'
import { QueryClient, VueQueryPlugin } from '@tanstack/vue-query'
import { createI18n } from 'vue-i18n'
import { serviceAccountMessages } from '../messages'
import { newRecordTarget } from '../api'
import ServiceAccountChoice from '../ServiceAccountChoice.vue'

const tokyo = '00000000-0000-4000-8000-000000000001'
const osaka = '00000000-0000-4000-8000-000000000002'

afterEach(() => {
  vi.unstubAllGlobals()
})

function account(id: string, name: string) {
  return { id, name, site: null, department: null, isDefault: false }
}

describe('ServiceAccountChoice', () => {
  it('targets a service account only while the page that creates the record is open', async () => {
    vi.stubGlobal(
      'fetch',
      vi.fn<typeof fetch>().mockImplementation(() =>
        Promise.resolve(
          Response.json({
            choices: [account(tokyo, '東京'), account(osaka, '大阪')],
            selected: null,
          }),
        ),
      ),
    )
    const wrapper = mount(ServiceAccountChoice, {
      global: {
        plugins: [
          [VueQueryPlugin, { queryClient: new QueryClient() }],
          createI18n({ legacy: false, locale: 'ja', messages: { ja: serviceAccountMessages } }),
        ],
      },
    })
    await flushPromises()
    expect(newRecordTarget.value).toBe(tokyo)

    wrapper.unmount()

    expect(newRecordTarget.value).toBeNull()
  })
})
