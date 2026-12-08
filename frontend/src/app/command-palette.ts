import { queueSearch } from '@/features/service-desk/queue'
import type { RouteLocationRaw } from 'vue-router'
import type { NavGroup } from './navigation'

export interface Command {
  id: string
  label: string
  hint: string
  to: RouteLocationRaw
}

const REQUEST_KEY = /^[a-z][a-z0-9]*-\d+$/i

export function commandsFor(
  query: string,
  groups: readonly NavGroup[],
  staff: boolean,
  labels: { openRequest: (key: string) => string; searchQueue: (text: string) => string },
): Command[] {
  const text = query.trim()
  const words = text
    .toLowerCase()
    .split(/\s+/)
    .filter((word) => word !== '')
  const pages = groups.flatMap((group) =>
    group.items
      .filter((item) => words.every((word) => item.label.toLowerCase().includes(word)))
      .map((item) => ({
        id: item.route,
        label: item.label,
        hint: group.label,
        to: { name: item.route },
      })),
  )
  const commands: Command[] = []
  if (REQUEST_KEY.test(text)) {
    const key = text.toUpperCase()
    commands.push({
      id: `request:${key}`,
      label: labels.openRequest(key),
      hint: '',
      to: staff
        ? { name: 'queue-request', params: { requestKey: key } }
        : { name: 'request', params: { requestKey: key } },
    })
  }
  commands.push(...pages)
  if (staff && text !== '') {
    commands.push({
      id: 'search',
      label: labels.searchQueue(text),
      hint: '',
      to: queueSearch(text),
    })
  }
  return commands
}
