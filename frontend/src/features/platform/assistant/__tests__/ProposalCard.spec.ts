import { describe, expect, it, vi } from 'vitest'
import { flushPromises, mount } from '@vue/test-utils'
import { QueryClient, VueQueryPlugin } from '@tanstack/vue-query'
import { createI18n } from 'vue-i18n'
import { createMemoryHistory, createRouter } from 'vue-router'
import type { ProposalOutcome } from '../conversation'
import { assistantMessages } from '../messages'
import ProposalCard from '../ProposalCard.vue'
import type { ProposalSender } from '../proposals'
import type { Proposal } from '../replier'

const request: Proposal = {
  kind: 'REQUEST',
  itService: 'NET',
  itServiceName: 'ネットワーク',
  requestTypeId: 't1',
  requestTypeName: '機器の故障',
  summary: 'プリンターが動かない',
  details: '3 階',
  answers: [{ fieldId: 'f1', label: '機器', value: 'プリンター' }],
}

const reply: Proposal = {
  kind: 'REPLY',
  key: 'NET-3',
  summary: 'VPN が切れる',
  body: '再起動しました',
  internal: false,
  asStaff: false,
}

function mountCard(
  proposal: Proposal,
  sender: ProposalSender,
  outcome: ProposalOutcome | null = null,
) {
  const queryClient = new QueryClient()
  const invalidate = vi.spyOn(queryClient, 'invalidateQueries')
  const wrapper = mount(ProposalCard, {
    props: { proposal, outcome, sender },
    global: {
      plugins: [
        createRouter({
          history: createMemoryHistory(),
          routes: [{ path: '/:any(.*)', component: { template: '<div />' } }],
        }),
        [VueQueryPlugin, { queryClient }],
        createI18n({ legacy: false, locale: 'ja', messages: { ja: assistantMessages } }),
      ],
    },
  })
  return { wrapper, invalidate }
}

function buttonNamed(wrapper: ReturnType<typeof mountCard>['wrapper'], name: string) {
  const button = wrapper.findAll('button').find((each) => each.text() === name)
  if (!button) throw new Error(`no button named ${name}`)
  return button
}

describe('ProposalCard', () => {
  it('sends the request as the asker edited it and reports the new key', async () => {
    const sender = vi.fn<ProposalSender>().mockResolvedValue('NET-9')
    const { wrapper, invalidate } = mountCard(request, sender)

    expect(wrapper.get('h3').text()).toBe('依頼の案')
    expect(wrapper.text()).toContain('ネットワーク の「機器の故障」')
    expect(wrapper.text()).toContain('機器プリンター')
    expect(wrapper.text()).toContain('まだ送っていません')
    await wrapper.get('input').setValue('  ')
    expect(buttonNamed(wrapper, 'この内容で依頼を出す').attributes('disabled')).toBeDefined()
    await wrapper.get('input').setValue('プリンターが印刷しない')
    await wrapper.get('textarea').setValue('2 階')
    await wrapper.get('form').trigger('submit')
    await flushPromises()

    expect(sender).toHaveBeenCalledWith(request, {
      summary: 'プリンターが印刷しない',
      details: '2 階',
      body: '',
    })
    expect(wrapper.emitted('settle')).toEqual([[{ kind: 'sent', key: 'NET-9' }]])
    expect(invalidate).toHaveBeenCalled()
  })

  it('names an internal note and sends the edited body', async () => {
    const sender = vi.fn<ProposalSender>().mockResolvedValue('NET-3')
    const { wrapper } = mountCard({ ...reply, internal: true, asStaff: true }, sender)

    expect(wrapper.get('h3').text()).toBe('社内メモの案')
    expect(wrapper.text()).toContain('依頼 NET-3: VPN が切れる')
    await wrapper.get('textarea').setValue('回線業者に連絡済み')
    await buttonNamed(wrapper, 'この内容で送る').trigger('submit')
    await wrapper.get('form').trigger('submit')
    await flushPromises()

    expect(sender).toHaveBeenCalledWith(
      { ...reply, internal: true, asStaff: true },
      { summary: '', details: '', body: '回線業者に連絡済み' },
    )
  })

  it('does not send an empty reply', async () => {
    const sender = vi.fn<ProposalSender>()
    const { wrapper } = mountCard(reply, sender)
    expect(wrapper.get('h3').text()).toBe('返信の案')

    await wrapper.get('textarea').setValue(' ')
    await wrapper.get('form').trigger('submit')

    expect(sender).not.toHaveBeenCalled()
  })

  it('keeps the form and tells when sending failed', async () => {
    const sender = vi.fn<ProposalSender>().mockRejectedValue(new Error('400'))
    const { wrapper } = mountCard(reply, sender)

    await wrapper.get('form').trigger('submit')
    await flushPromises()

    expect(wrapper.get('[role="alert"]').text()).toContain('送れませんでした')
    expect(wrapper.emitted('settle')).toBeUndefined()
    expect(buttonNamed(wrapper, 'この内容で送る').attributes('disabled')).toBeUndefined()
  })

  it('can be dismissed', async () => {
    const { wrapper } = mountCard(reply, vi.fn<ProposalSender>())

    await buttonNamed(wrapper, '取りやめる').trigger('click')

    expect(wrapper.emitted('settle')).toEqual([[{ kind: 'dismissed' }]])
  })

  it('shows what became of it instead of the form', () => {
    const created = mountCard(request, vi.fn<ProposalSender>(), { kind: 'sent', key: 'NET-9' })
    expect(created.wrapper.find('form').exists()).toBe(false)
    expect(created.wrapper.get('[role="status"]').text()).toContain('依頼 NET-9 を出しました。')
    expect(created.wrapper.get('a').attributes('href')).toBe('/requests/NET-9')

    const replied = mountCard(reply, vi.fn<ProposalSender>(), { kind: 'sent', key: 'NET-3' })
    expect(replied.wrapper.get('[role="status"]').text()).toContain('送りました。')

    const dismissed = mountCard(reply, vi.fn<ProposalSender>(), { kind: 'dismissed' })
    expect(dismissed.wrapper.find('form').exists()).toBe(false)
    expect(dismissed.wrapper.text()).toContain('取りやめました。')
  })
})
