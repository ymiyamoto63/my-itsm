import { afterEach, describe, expect, it, vi } from 'vitest'
import { flushPromises, mount } from '@vue/test-utils'
import { QueryClient, VueQueryPlugin } from '@tanstack/vue-query'
import { createI18n } from 'vue-i18n'
import { taskMessages } from '../messages'
import ChoiceField from '@/shared/ui/ChoiceField.vue'
import TasksCard from '../TasksCard.vue'

afterEach(() => {
  vi.unstubAllGlobals()
})

const person = { id: '019a0000-0000-7000-8000-000000000001', displayName: '担当 花子' }
const team = { id: '019a0000-0000-7000-8000-000000000002', name: 'ネットワーク' }

function task(id: string, title: string, status: string) {
  return {
    id,
    title,
    team,
    assignee: null,
    status,
    createdBy: person,
    createdAt: '2026-12-03T00:00:00Z',
    completedAt: status === 'DONE' ? '2026-12-03T01:00:00Z' : null,
  }
}

const open = task('019a0000-0000-7000-8000-000000000003', '回線を開通する', 'TODO')
const former = { id: '019a0000-0000-7000-8000-000000000005', displayName: '異動した 太郎' }
const closed = {
  ...task('019a0000-0000-7000-8000-000000000004', 'PC を用意する', 'DONE'),
  assignee: former,
}

function mountCard() {
  const fetchMock = vi.fn<typeof fetch>().mockImplementation((input) => {
    const url = input as string
    if (url.endsWith('/teams')) return Promise.resolve(Response.json([]))
    if (url.endsWith('/api/staff')) return Promise.resolve(Response.json([person]))
    if (url.endsWith('/tasks')) return Promise.resolve(Response.json([open, closed]))
    return Promise.resolve(Response.json(open))
  })
  vi.stubGlobal('fetch', fetchMock)
  const queryClient = new QueryClient({ defaultOptions: { queries: { retry: false } } })
  const wrapper = mount(TasksCard, {
    props: { requestKey: 'IT-1', itServiceKey: 'IT' },
    global: {
      plugins: [
        [VueQueryPlugin, { queryClient }],
        createI18n({ legacy: false, locale: 'ja', messages: { ja: taskMessages } }),
      ],
    },
  })
  return { wrapper, fetchMock }
}

function propsOf(field: { props: () => unknown }) {
  return field.props() as { label?: string; modelValue?: string | null }
}

function fieldLabelled(wrapper: ReturnType<typeof mountCard>['wrapper'], label: string) {
  const field = wrapper
    .findAllComponents(ChoiceField)
    .find((candidate) => propsOf(candidate).label === label)
  if (field === undefined) throw new Error(`no field labelled ${label}`)
  return field
}

describe('TasksCard', () => {
  it('shows how many tasks are done', async () => {
    const { wrapper } = mountCard()
    await flushPromises()

    expect(wrapper.text()).toContain('1 / 2 完了')
    expect(wrapper.text()).toContain('回線を開通する')
  })

  it('keeps the rest of a task when only its status changes', async () => {
    const { wrapper, fetchMock } = mountCard()
    await flushPromises()

    fieldLabelled(wrapper, 'タスク「回線を開通する」の状態').vm.$emit('update:modelValue', 'DONE')
    await flushPromises()

    const [path, init] = fetchMock.mock.calls.find(([, sent]) => sent?.method === 'PUT') ?? []
    expect(path).toBe(`/api/requests/IT-1/tasks/${open.id}`)
    expect(JSON.parse(init?.body as string)).toEqual({
      title: '回線を開通する',
      teamId: team.id,
      assigneeId: null,
      status: 'DONE',
    })
  })

  it('still shows an assignee who is no longer among the staff', async () => {
    const { wrapper } = mountCard()
    await flushPromises()

    const field = fieldLabelled(wrapper, 'タスク「PC を用意する」の担当者')
    expect(propsOf(field).modelValue).toBe(former.id)
    expect(field.text()).toContain('異動した 太郎')
  })
})
