import { describe, expect, it } from 'vitest'
import { mount } from '@vue/test-utils'
import { ref } from 'vue'
import { createI18n } from 'vue-i18n'
import { HttpError } from '@/shared/api/http'
import { sharedMessages } from '@/shared/i18n/messages'
import QueryState from '../QueryState.vue'

function query(state: { isPending?: boolean; error?: unknown }) {
  return {
    isPending: ref(state.isPending ?? false),
    isError: ref(state.error !== undefined),
    error: ref(state.error ?? null),
  }
}

function render(queries: ReturnType<typeof query>[], notFound?: string) {
  const i18n = createI18n({ legacy: false, locale: 'ja', messages: { ja: sharedMessages } })
  return mount(QueryState, {
    props: { queries, notFound },
    slots: { default: '<p>中身</p>' },
    global: { plugins: [i18n] },
  })
}

describe('QueryState', () => {
  it('waits while any query is loading', () => {
    const wrapper = render([query({}), query({ isPending: true })])

    const skeleton = wrapper.get('[role="status"]')
    expect(skeleton.attributes('aria-label')).toBe('読み込み中…')
    expect(wrapper.text()).not.toContain('中身')
  })

  it('reports a failure instead of the content', () => {
    const wrapper = render([query({}), query({ error: new HttpError(500) })], '見つかりません')

    expect(wrapper.get('[role="alert"]').text()).toBe('読み込めませんでした。')
  })

  it('says what was not found when the server answers 404', () => {
    const wrapper = render([query({ error: new HttpError(404) })], '見つかりません')

    expect(wrapper.get('[role="alert"]').text()).toBe('見つかりません')
  })

  it('shows the content once every query has loaded', () => {
    const wrapper = render([query({}), query({})])

    expect(wrapper.text()).toBe('中身')
  })
})
