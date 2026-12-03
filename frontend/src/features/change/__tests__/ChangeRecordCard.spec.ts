import { afterEach, describe, expect, it, vi } from 'vitest'
import { flushPromises, mount } from '@vue/test-utils'
import { QueryClient, VueQueryPlugin } from '@tanstack/vue-query'
import { createI18n } from 'vue-i18n'
import { changeMessages } from '../messages'
import ChangeRecordCard from '../ChangeRecordCard.vue'

afterEach(() => {
  vi.unstubAllGlobals()
})

function mountCard(record: object, resolved: boolean) {
  const fetchMock = vi
    .fn<typeof fetch>()
    .mockImplementation(() => Promise.resolve(Response.json(record)))
  vi.stubGlobal('fetch', fetchMock)
  const queryClient = new QueryClient({ defaultOptions: { queries: { retry: false } } })
  const wrapper = mount(ChangeRecordCard, {
    props: { changeKey: 'IT-1', resolved },
    global: {
      plugins: [
        [VueQueryPlugin, { queryClient }],
        createI18n({ legacy: false, locale: 'ja', messages: { ja: changeMessages } }),
      ],
    },
  })
  return { wrapper, fetchMock }
}

describe('ChangeRecordCard', () => {
  it('shows a standard change as fixed and asks for a review only once the change is resolved', async () => {
    const { wrapper } = mountCard({ type: 'STANDARD', rollbackPlan: '', review: null }, false)
    await flushPromises()

    expect(wrapper.find('#change-type').exists()).toBe(false)
    expect(wrapper.text()).toContain('標準の変更')
    expect(wrapper.text()).toContain('依頼を解決にすると、レビューを残せます。')
    expect(wrapper.find('#change-result').exists()).toBe(false)
  })

  it('needs notes for a change that did not fully succeed', async () => {
    const { wrapper, fetchMock } = mountCard(
      { type: 'NORMAL', rollbackPlan: '', review: null },
      true,
    )
    await flushPromises()

    await wrapper.get('#change-result').setValue('FAILED')
    const save = wrapper.findAll('button[type="submit"]').at(1)
    expect(save?.attributes('disabled')).toBeDefined()
    await wrapper.get('#change-review-notes').setValue(' 戻した ')
    expect(save?.attributes('disabled')).toBeUndefined()
    await wrapper.findAll('form').at(1)?.trigger('submit')
    await flushPromises()

    const [path, init] = fetchMock.mock.calls.at(-1) ?? []
    expect(path).toBe('/api/requests/IT-1/change-record/review')
    expect(JSON.parse(init?.body as string)).toEqual({ result: 'FAILED', notes: '戻した' })
  })
})
