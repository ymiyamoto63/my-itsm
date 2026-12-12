import { afterEach, describe, expect, it, vi } from 'vitest'
import { flushPromises, mount } from '@vue/test-utils'
import { QueryClient, VueQueryPlugin } from '@tanstack/vue-query'
import { createI18n } from 'vue-i18n'
import { changeMessages } from '../messages'
import ChangeCard from '../ChangeCard.vue'

afterEach(() => {
  vi.unstubAllGlobals()
})

function mountCard(record: object, resolved: boolean) {
  const fetchMock = vi
    .fn<typeof fetch>()
    .mockImplementation(() => Promise.resolve(Response.json(record)))
  vi.stubGlobal('fetch', fetchMock)
  const queryClient = new QueryClient({ defaultOptions: { queries: { retry: false } } })
  const wrapper = mount(ChangeCard, {
    props: { changeKey: 'IT-1', resolved },
    global: {
      stubs: { RouterLink: true },
      plugins: [
        [VueQueryPlugin, { queryClient }],
        createI18n({ legacy: false, locale: 'ja', messages: { ja: changeMessages } }),
      ],
    },
  })
  return { wrapper, fetchMock }
}

describe('ChangeCard', () => {
  it('shows a standard change as fixed and asks for a review only once the change is resolved', async () => {
    const { wrapper } = mountCard(
      { type: 'STANDARD', plan: null, rollbackPlan: '', review: null },
      false,
    )
    await flushPromises()

    expect(wrapper.find('#change-type').exists()).toBe(false)
    expect(wrapper.text()).toContain('標準の変更')
    expect(wrapper.text()).toContain('依頼を解決にすると、レビューを残せます。')
    expect(wrapper.find('#change-result').exists()).toBe(false)
  })

  it('needs notes for a change that did not fully succeed', async () => {
    const { wrapper, fetchMock } = mountCard(
      { type: 'NORMAL', plan: null, rollbackPlan: '', review: null },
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

  it('saves the kind, the plan and the rollback together, and leaves the plan out until both times are in', async () => {
    const { wrapper, fetchMock } = mountCard(
      { type: 'NORMAL', plan: null, rollbackPlan: '', review: null },
      false,
    )
    await flushPromises()
    const save = wrapper.findAll('button[type="submit"]').at(0)

    await wrapper.get('#change-start').setValue('2031-02-01T10:00')
    expect(wrapper.text()).toContain('時間帯は開始と終了の両方を入れてください。')
    expect(save?.attributes('disabled')).toBeDefined()
    await wrapper.get('#change-end').setValue('2031-02-01T12:00')
    await wrapper.get('#change-type').setValue('EMERGENCY')
    await wrapper.get('#change-risk').setValue('HIGH')
    await wrapper.get('#change-rollback-plan').setValue(' 戻す ')
    await wrapper.findAll('form').at(0)?.trigger('submit')
    await flushPromises()

    const saved = fetchMock.mock.calls.find(
      ([path, init]) => path === '/api/requests/IT-1/change-record' && init?.method === 'PUT',
    )
    expect(JSON.parse(saved?.[1]?.body as string)).toEqual({
      type: 'EMERGENCY',
      plan: {
        risk: 'HIGH',
        start: new Date('2031-02-01T10:00').toISOString(),
        end: new Date('2031-02-01T12:00').toISOString(),
      },
      rollbackPlan: '戻す',
    })
  })
})
