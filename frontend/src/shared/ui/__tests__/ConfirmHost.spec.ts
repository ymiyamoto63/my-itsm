import { afterEach, describe, expect, it } from 'vitest'
import { flushPromises, mount } from '@vue/test-utils'
import { createI18n } from 'vue-i18n'
import { sharedMessages } from '@/shared/i18n/messages'
import ConfirmHost from '../ConfirmHost.vue'
import { confirmAction, pendingConfirmation } from '../confirm'

function render() {
  const i18n = createI18n({ legacy: false, locale: 'ja', messages: { ja: sharedMessages } })
  return mount(ConfirmHost, { global: { plugins: [i18n] }, attachTo: document.body })
}

function buttonNamed(name: string) {
  const button = [...document.querySelectorAll('button')].find(
    (candidate) => candidate.textContent.trim() === name,
  )
  if (button === undefined) throw new Error(`no button named ${name}`)
  return button
}

afterEach(() => {
  pendingConfirmation.value?.answer(false)
  document.body.innerHTML = ''
})

describe('ConfirmHost', () => {
  it('goes ahead when the action is pressed', async () => {
    const wrapper = render()
    const answer = confirmAction({
      message: '記事を消しますか?',
      action: '削除',
      destructive: true,
    })
    await flushPromises()
    expect(document.body.textContent).toContain('記事を消しますか?')

    buttonNamed('削除').click()

    await expect(answer).resolves.toBe(true)
    wrapper.unmount()
  })

  it('does nothing when cancelled', async () => {
    const wrapper = render()
    const answer = confirmAction({ message: '記事を消しますか?', action: '削除' })
    await flushPromises()

    buttonNamed('キャンセル').click()

    await expect(answer).resolves.toBe(false)
    wrapper.unmount()
  })
})
