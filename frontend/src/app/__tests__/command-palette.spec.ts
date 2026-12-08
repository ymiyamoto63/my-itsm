import { describe, expect, it } from 'vitest'
import { commandsFor } from '../command-palette'
import type { NavGroup } from '../navigation'

const groups: NavGroup[] = [
  {
    label: 'サービスデスク',
    items: [
      { route: 'queue', label: 'キュー', icon: 'queue' },
      { route: 'alerts', label: 'アラート', icon: 'bell-ring' },
    ],
  },
  { label: 'ヘルプ', items: [{ route: 'manual', label: 'マニュアル', icon: 'help' }] },
]
const labels = {
  openRequest: (key: string) => `依頼 ${key} を開く`,
  searchQueue: (text: string) => `キューで「${text}」を探す`,
}

describe('commandsFor', () => {
  it('lists every page when nothing is typed', () => {
    expect(commandsFor('', groups, true, labels).map((command) => command.id)).toEqual([
      'queue',
      'alerts',
      'manual',
    ])
  })

  it('narrows the pages by the words typed and offers a queue search to staff', () => {
    expect(commandsFor('アラ', groups, true, labels).map((command) => command.label)).toEqual([
      'アラート',
      'キューで「アラ」を探す',
    ])
    expect(commandsFor('アラ', groups, true, labels).at(-1)?.to).toEqual({
      name: 'queue',
      query: { view: 'custom', text: 'アラ' },
    })
    expect(commandsFor('アラ', groups, false, labels).map((command) => command.label)).toEqual([
      'アラート',
    ])
  })

  it('opens a request by its key, on the queue for staff and on the portal for customers', () => {
    expect(commandsFor('net-12', groups, true, labels)[0]).toEqual({
      id: 'request:NET-12',
      label: '依頼 NET-12 を開く',
      hint: '',
      to: { name: 'queue-request', params: { requestKey: 'NET-12' } },
    })
    expect(commandsFor('NET-12', groups, false, labels)[0]?.to).toEqual({
      name: 'request',
      params: { requestKey: 'NET-12' },
    })
  })
})
