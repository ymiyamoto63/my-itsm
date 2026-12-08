import { afterEach, describe, expect, it } from 'vitest'
import { flushPromises, mount } from '@vue/test-utils'
import { VueQueryPlugin } from '@tanstack/vue-query'
import { createI18n } from 'vue-i18n'
import { createMemoryHistory, createRouter } from 'vue-router'
import type { Role } from '@/features/platform/auth'
import { useConversation } from '../conversation'
import { assistantMessages } from '../messages'
import AssistantPanel from '../AssistantPanel.vue'
import type { AssistantReplier } from '../replier'

afterEach(() => {
  useConversation().clear()
})

const blank = { template: '<div />' }

const notConnected: AssistantReplier = () => Promise.resolve({ kind: 'not-connected' })

async function mountPanel(
  role: Role,
  path: string,
  replier: AssistantReplier = notConnected,
  connected = false,
) {
  const router = createRouter({
    history: createMemoryHistory(),
    routes: [
      { path: '/', name: 'home', component: blank },
      { path: '/requests/:requestKey', name: 'request', component: blank },
    ],
  })
  await router.push(path)
  const wrapper = mount(AssistantPanel, {
    props: { role, connected, replier },
    global: {
      plugins: [
        router,
        VueQueryPlugin,
        createI18n({ legacy: false, locale: 'ja', messages: { ja: assistantMessages } }),
      ],
    },
  })
  return { wrapper, router }
}

function buttonNamed(wrapper: Awaited<ReturnType<typeof mountPanel>>['wrapper'], name: string) {
  const button = wrapper.findAll('button').find((each) => each.text() === name)
  if (!button) throw new Error(`no button named ${name}`)
  return button
}

describe('AssistantPanel', () => {
  it('tells that no AI is connected yet', async () => {
    const { wrapper } = await mountPanel('CUSTOMER', '/')

    expect(wrapper.get('[role="note"]').text()).toContain('AI はまだ接続されていません')
  })

  it('sends a starter prompt and shows the not-connected reply', async () => {
    const { wrapper } = await mountPanel('CUSTOMER', '/')

    await buttonNamed(wrapper, 'VPN につながらない').trigger('click')
    await flushPromises()

    const log = wrapper.get('[role="log"]').text()
    expect(log).toContain('VPN につながらない')
    expect(log).toContain('まだ AI に接続されていないため、お答えできません。')
  })

  it('hides the not-connected note once the AI is connected', async () => {
    const { wrapper } = await mountPanel('CUSTOMER', '/', notConnected, true)

    expect(wrapper.find('[role="note"]').exists()).toBe(false)
  })

  it('shows the answer as it streams in and links the cited articles and requests', async () => {
    let finish: () => void = () => undefined
    const replier: AssistantReplier = (_question, onText) => {
      onText('証明書を')
      return new Promise((resolve) => {
        finish = () => {
          resolve({
            kind: 'answer',
            text: '証明書を入れ直してください [1]',
            citations: [
              { n: 1, title: '社外から VPN', path: '/portal/NET/articles/1' },
              { n: 2, title: 'NET-3 VPN が切れる', path: '/requests/NET-3' },
            ],
            proposals: [],
          })
        }
      })
    }
    const { wrapper } = await mountPanel('CUSTOMER', '/', replier, true)

    await buttonNamed(wrapper, 'VPN につながらない').trigger('click')
    await flushPromises()
    expect(wrapper.get('[role="log"]').text()).toContain('証明書を')
    expect(wrapper.get('[role="log"]').text()).not.toContain('考えています')

    finish()
    await flushPromises()
    const [article, request] = wrapper.findAll('nav[aria-label="参考にした情報"] a')
    expect(article?.text()).toBe('[1] 社外から VPN')
    expect(article?.attributes('href')).toBe('/portal/NET/articles/1')
    expect(article?.attributes('target')).toBeUndefined()
    expect(request?.text()).toBe('[2] NET-3 VPN が切れる')
    expect(request?.attributes('href')).toBe('/requests/NET-3')
  })

  it('offers staff the handling prompts', async () => {
    const { wrapper } = await mountPanel('AGENT', '/')

    expect(wrapper.findAll('li button').map((button) => button.text())).toEqual([
      'この依頼を要約して',
      '返信の下書きを作って',
      '似た依頼やナレッジを探して',
    ])
  })

  it('takes the request on screen as the context until removed', async () => {
    const { wrapper, router } = await mountPanel('AGENT', '/requests/SYS-12')

    expect(wrapper.text()).toContain('この画面: 依頼 SYS-12')
    await wrapper.get('[aria-label="依頼 SYS-12 を会話の文脈から外す"]').trigger('click')
    expect(wrapper.text()).not.toContain('この画面: 依頼 SYS-12')

    await router.push('/requests/SYS-13')
    await flushPromises()
    expect(wrapper.text()).toContain('この画面: 依頼 SYS-13')
  })

  it('sends with Enter but not while composing or with Shift', async () => {
    const { wrapper } = await mountPanel('CUSTOMER', '/')
    const input = wrapper.get('textarea')

    await input.setValue('こんにちは')
    await input.trigger('keydown', { key: 'Enter', shiftKey: true })
    await input.trigger('keydown', { key: 'Enter', isComposing: true })
    expect(wrapper.find('[role="log"]').exists()).toBe(false)

    await input.trigger('keydown', { key: 'Enter' })
    await flushPromises()
    expect(wrapper.get('[role="log"]').text()).toContain('こんにちは')
    expect((input.element as HTMLTextAreaElement).value).toBe('')
  })

  it('starts a new conversation', async () => {
    const { wrapper } = await mountPanel('CUSTOMER', '/')
    await wrapper.get('textarea').setValue('こんにちは')
    await wrapper.get('form').trigger('submit')
    await flushPromises()

    await buttonNamed(wrapper, '新しい会話').trigger('click')

    expect(wrapper.find('[role="log"]').exists()).toBe(false)
  })

  it('shows the proposals of an answer and remembers when one was dismissed', async () => {
    const replier: AssistantReplier = () =>
      Promise.resolve({
        kind: 'answer',
        text: '返信の案を作りました。',
        citations: [],
        proposals: [
          {
            kind: 'REPLY',
            key: 'NET-3',
            summary: 'VPN が切れる',
            body: '再起動しました',
            internal: false,
            asStaff: false,
          },
        ],
      })
    const { wrapper } = await mountPanel('CUSTOMER', '/', replier, true)
    await wrapper.get('textarea').setValue('返信して')
    await wrapper.get('form').trigger('submit')
    await flushPromises()

    expect(wrapper.get('[role="log"] h3').text()).toBe('返信の案')
    await buttonNamed(wrapper, '取りやめる').trigger('click')

    expect(wrapper.get('[role="log"]').text()).toContain('取りやめました。')
    expect(wrapper.find('[role="log"] form').exists()).toBe(false)
  })
})
