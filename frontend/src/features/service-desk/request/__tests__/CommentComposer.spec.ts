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

function mountComposer() {
  const answers: ((response: Response) => void)[] = []
  vi.stubGlobal(
    'fetch',
    vi.fn<typeof fetch>().mockImplementation(
      () =>
        new Promise((resolve) => {
          answers.push(resolve)
        }),
    ),
  )
  const wrapper = mount(CommentComposer, {
    props: { requestKey: 'NET-1', author: 'reporter' },
    global: {
      plugins: [
        [VueQueryPlugin, { queryClient: new QueryClient() }],
        createI18n({ legacy: false, locale: 'ja', messages: { ja: requestMessages } }),
      ],
    },
  })
  const textarea = wrapper.get('textarea')
  return {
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
})
