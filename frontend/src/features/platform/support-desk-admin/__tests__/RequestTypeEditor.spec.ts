import { afterEach, describe, expect, it, vi } from 'vitest'
import { flushPromises, mount } from '@vue/test-utils'
import { QueryClient, VueQueryPlugin } from '@tanstack/vue-query'
import { createI18n } from 'vue-i18n'
import { portalMessages } from '@/features/service-desk/portal'
import { sharedMessages } from '@/shared/i18n/messages'
import { supportDeskAdminMessages } from '../messages'
import RequestTypeEditor from '../RequestTypeEditor.vue'

afterEach(() => {
  vi.unstubAllGlobals()
})

const saved = {
  id: '0193a1f2-7c4e-7b2a-9d1e-3f5a6b7c8d9e',
  name: '備品の購入',
  description: '',
  group: '',
  workCategory: 'CHANGE',
  standardChange: false,
  fields: [
    {
      id: '0193a1f2-7c4e-7b2a-9d1e-3f5a6b7c8d01',
      label: '品名',
      kind: 'SHORT_TEXT',
      required: true,
      options: [],
      shownWhen: null,
    },
  ],
}

function mountEditor() {
  const queryClient = new QueryClient({ defaultOptions: { mutations: { retry: false } } })
  return mount(RequestTypeEditor, {
    props: { supportDeskKey: 'GA', requestType: null, groups: [] },
    global: {
      plugins: [
        [VueQueryPlugin, { queryClient }],
        createI18n({
          legacy: false,
          locale: 'ja',
          messages: { ja: { ...sharedMessages, ...portalMessages, ...supportDeskAdminMessages } },
        }),
      ],
    },
  })
}

describe('RequestTypeEditor', () => {
  it('builds a new request type, previews it, and saves it', async () => {
    const fetchMock = vi.fn<typeof fetch>().mockResolvedValue(Response.json(saved))
    vi.stubGlobal('fetch', fetchMock)
    const wrapper = mountEditor()
    const save = wrapper.get('button[type="submit"]')

    expect(save.attributes('disabled')).toBeDefined()

    await wrapper.get('#type-name').setValue('備品の購入')
    await wrapper.get('#type-work-category').setValue('CHANGE')
    await wrapper.get('button[type="button"]').trigger('click')
    await wrapper.get('[data-test="field-label"]').setValue('品名')
    await wrapper.get('[data-test="field-required"]').setValue(true)

    expect(wrapper.findAll('[data-test="form-label"]').map((label) => label.text())).toEqual([
      '要約 *',
      '詳細',
      '品名 *',
    ])

    await wrapper.get('form').trigger('submit')
    await flushPromises()

    const [path, init] = fetchMock.mock.calls[0] ?? []
    expect(path).toBe('/api/support-desks/GA/request-types')
    expect(init?.method).toBe('POST')
    expect(JSON.parse(init?.body as string)).toEqual({
      name: '備品の購入',
      description: '',
      group: '',
      workCategory: 'CHANGE',
      standardChange: false,
      fields: [{ label: '品名', kind: 'SHORT_TEXT', required: true, options: [], shownWhen: null }],
    })
    expect(wrapper.emitted('saved')?.[0]).toEqual([saved])
  })

  it('offers a standard change only for a change request type', async () => {
    const fetchMock = vi.fn<typeof fetch>().mockResolvedValue(Response.json(saved))
    vi.stubGlobal('fetch', fetchMock)
    const wrapper = mountEditor()

    await wrapper.get('#type-name').setValue('証明書の更新')
    expect(wrapper.find('[data-test="standard-change"]').exists()).toBe(false)
    await wrapper.get('#type-work-category').setValue('CHANGE')
    await wrapper.get('[data-test="standard-change"]').setValue(true)
    await wrapper.get('form').trigger('submit')
    await flushPromises()

    const [, init] = fetchMock.mock.calls[0] ?? []
    expect(JSON.parse(init?.body as string)).toMatchObject({
      workCategory: 'CHANGE',
      standardChange: true,
    })
  })

  it('keeps save disabled while a select field has no options', async () => {
    vi.stubGlobal('fetch', vi.fn<typeof fetch>())
    const wrapper = mountEditor()

    await wrapper.get('#type-name').setValue('アカウント申請')
    await wrapper.get('button[type="button"]').trigger('click')
    await wrapper.get('[data-test="field-label"]').setValue('システム')
    await wrapper.get('[data-test="field-kind"]').setValue('SELECT')

    expect(wrapper.get('button[type="submit"]').attributes('disabled')).toBeDefined()
    expect(wrapper.text()).toContain(
      supportDeskAdminMessages.supportDeskAdmin.problems.optionsRequired,
    )

    await wrapper.get('[data-test="field-options"]').setValue('メール\nWiki')

    expect(wrapper.get('button[type="submit"]').attributes('disabled')).toBeUndefined()
  })
})
