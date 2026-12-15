import type { MyRequests, MyRequestsFilter } from '@/features/service-desk/request'

export const requestViews = ['mine', 'organization'] as const
export type RequestView = (typeof requestViews)[number]

export const progressFilters = ['all', 'open', 'done'] as const
export type ProgressFilter = (typeof progressFilters)[number]

const MAX_WORDS = 10

interface RequestChoice {
  view: RequestView
  organizationId: string | null
  progress: ProgressFilter
  text: string
}

const apiProgress = { all: 'ALL', open: 'OPEN', done: 'DONE' } as const

export function myRequestsFilter(choice: RequestChoice): MyRequestsFilter {
  return {
    view: choice.view === 'mine' ? 'MINE' : 'ORGANIZATION',
    group: choice.view === 'mine' ? null : choice.organizationId,
    progress: apiProgress[choice.progress],
    text: choice.text.split(/\s+/).filter(Boolean).slice(0, MAX_WORDS).join(' '),
  }
}

export function countOf(counts: MyRequests['counts'], groupId: string): number {
  return counts.groups.find((group) => group.id === groupId)?.requests ?? 0
}

export function defaultSharing(
  organizations: readonly { id: string }[],
  remembered: string | null,
): string | null {
  const known = organizations.find((organization) => organization.id === remembered)
  return known?.id ?? organizations[0]?.id ?? null
}
