import { afterEach, describe, expect, it, vi } from 'vitest'
import { flushPromises, mount } from '@vue/test-utils'
import { QueryClient, VueQueryPlugin } from '@tanstack/vue-query'
import { createI18n } from 'vue-i18n'
import { requestMessages } from '../messages'
import CommentComposer from '../CommentComposer.vue'

afterEach(() => {
  vi.unstubAllGlobals()
  localStorage.clear()
})

const activity = {
  actor: { type: 'PERSON', id: '019a0000-0000-7000-8000-000000000001', displayName: '利用者' },
  at: '2026-12-26T00:00:00Z',
  change: { type: 'CHANGE_PLANNED', risk: 'LOW' },
}

const colleague = { id: '019a0000-0000-7000-8000-000000000002', displayName: '担当 花子' }

function mountComposer(author: 'reporter' | 'staff' = 'reporter') {
  const answers: ((response: Response) => void)[] = []
  const fetchMock = vi.fn<typeof fetch>().mockImplementation((input) => {
    if ((input as string).endsWith('/api/staff')) return Promise.resolve(Response.json([colleague]))
    return new Promise((resolve) => {
      answers.push(resolve)
    })
  })
  vi.stubGlobal('fetch', fetchMock)
  const wrapper = mount(CommentComposer, {
    props: { requestKey: 'NET-1', author },
    global: {
      plugins: [
        [VueQueryPlugin, { queryClient: new QueryClient() }],
        createI18n({ legacy: false, locale: 'ja', messages: { ja: requestMessages } }),
      ],
    },
  })
  const textarea = wrapper.get('textarea')
  return {
    wrapper,
    fetchMock,
    textarea,
    send: async (text: string) => {
      await textarea.setValue(text)
      await wrapper.get('form').trigger('submit')
      await flushPromises()
    },
    answer: async () => {
      answers.shift()?.(Response.json(activity))
      await flushPromises()
    },
  }
}

describe('CommentComposer', () => {
  it('empties the field once the reply is sent', async () => {
    const { textarea, send, answer } = mountComposer()
    await send('最初の返信')
    await answer()
    expect(textarea.element.value).toBe('')
  })

  it('keeps what was typed while the reply was being sent', async () => {
    const { textarea, send, answer } = mountComposer()
    await send('最初の返信')
    await textarea.setValue('次の返信')
    await answer()
    expect(textarea.element.value).toBe('次の返信')
  })

  it('sends the colleagues mentioned in a staff comment', async () => {
    const { wrapper, fetchMock, textarea } = mountComposer('staff')
    await flushPromises()
    textarea.element.value = '@担当'
    await textarea.trigger('input')
    await textarea.trigger('keydown', { key: 'Enter' })
    await wrapper.get('form').trigger('submit')
    await flushPromises()

    const sent = fetchMock.mock.calls.find(([url]) => (url as string).endsWith('/comments'))
    expect(JSON.parse(sent?.[1]?.body as string)).toMatchObject({ mentionIds: [colleague.id] })
  })
})
