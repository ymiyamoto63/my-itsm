import type { LocationQuery, LocationQueryRaw } from 'vue-router'
import type { QueryOf } from '@/shared/api/contract'
import { workCategories, type WorkCategory } from '@/features/platform/it-service'
import {
  priorities,
  statusCategories,
  type Priority,
  type StatusCategory,
} from '@/features/service-desk/request'

export const slaConditions = ['ANY', 'AT_RISK', 'BREACHED'] as const
type SlaCondition = (typeof slaConditions)[number]

export const queueOrders = [
  'RECENTLY_UPDATED',
  'LEAST_RECENTLY_UPDATED',
  'NEWEST',
  'OLDEST',
  'PRIORITY',
  'ORGANIZATION',
] as const
export type QueueOrder = (typeof queueOrders)[number]

export const createdWithinChoices = [1, 7, 30, 90] as const
export const notUpdatedForChoices = [1, 3, 7, 30] as const

export interface QueueFilter {
  itServices: string[]
  requestTypes: string[]
  workCategories: WorkCategory[]
  statuses: StatusCategory[]
  priorities: Priority[]
  assignees: { me: boolean; unassigned: boolean; users: string[] }
  teams: string[]
  organizations: string[]
  plans: string[]
  sla: SlaCondition
  labels: string[]
  text: string
  reporter: string
  createdWithinDays: number | null
  notUpdatedForDays: number | null
  order: QueueOrder
}

export const queueViews = ['MINE', 'UNASSIGNED', 'OPEN', 'DONE'] as const
export type QueueView = (typeof queueViews)[number]

const ME = 'me'
const NOBODY = 'none'
const openStatuses: StatusCategory[] = [
  'WAITING_FOR_SUPPORT',
  'IN_PROGRESS',
  'WAITING_FOR_CUSTOMER',
  'WAITING_FOR_VENDOR',
]

export function emptyFilter(): QueueFilter {
  return {
    itServices: [],
    requestTypes: [],
    workCategories: [],
    statuses: [],
    priorities: [],
    assignees: { me: false, unassigned: false, users: [] },
    teams: [],
    organizations: [],
    plans: [],
    sla: 'ANY',
    labels: [],
    text: '',
    reporter: '',
    createdWithinDays: null,
    notUpdatedForDays: null,
    order: 'RECENTLY_UPDATED',
  }
}

export function activeConditionCount(filter: QueueFilter): number {
  const lists = [
    filter.itServices,
    filter.requestTypes,
    filter.workCategories,
    filter.statuses,
    filter.priorities,
    filter.teams,
    filter.organizations,
    filter.plans,
    filter.labels,
  ]
  const assigned =
    filter.assignees.me || filter.assignees.unassigned || filter.assignees.users.length > 0
  return [
    ...lists.map((values) => values.length > 0),
    assigned,
    filter.sla !== 'ANY',
    filter.reporter !== '',
    filter.createdWithinDays !== null,
    filter.notUpdatedForDays !== null,
  ].filter(Boolean).length
}

export function presetFilter(view: QueueView): QueueFilter {
  const base = emptyFilter()
  switch (view) {
    case 'MINE':
      return { ...base, statuses: openStatuses, assignees: { ...base.assignees, me: true } }
    case 'UNASSIGNED':
      return { ...base, statuses: openStatuses, assignees: { ...base.assignees, unassigned: true } }
    case 'OPEN':
      return { ...base, statuses: openStatuses }
    case 'DONE':
      return { ...base, statuses: ['RESOLVED', 'CLOSED'] }
  }
}

function listOf(value: LocationQuery[string] | undefined): string[] {
  if (value === undefined || value === null) return []
  return (Array.isArray(value) ? value : [value]).filter((item): item is string => item !== null)
}

function known<T extends string>(values: readonly T[], raw: string[]): T[] {
  return values.filter((value) => raw.includes(value))
}

function dayChoice(choices: readonly number[], raw: string | undefined): number | null {
  return choices.find((days) => String(days) === raw) ?? null
}

export const CUSTOM_VIEW = 'custom'

export function queueSearch(text: string) {
  return { name: 'queue', query: { view: CUSTOM_VIEW, text } }
}

export function filterFromQuery(query: LocationQuery): QueueFilter {
  const assignees = listOf(query.assignee)
  const sla = listOf(query.sla)[0]
  return {
    itServices: listOf(query.itService),
    requestTypes: listOf(query.requestType),
    workCategories: known(workCategories, listOf(query.workCategory)),
    statuses: known(statusCategories, listOf(query.status)),
    priorities: known(priorities, listOf(query.priority)),
    assignees: {
      me: assignees.includes(ME),
      unassigned: assignees.includes(NOBODY),
      users: assignees.filter((token) => token !== ME && token !== NOBODY),
    },
    teams: listOf(query.team),
    organizations: listOf(query.organization),
    plans: listOf(query.plan),
    sla: slaConditions.find((condition) => condition === sla) ?? 'ANY',
    labels: listOf(query.label),
    text: listOf(query.text)[0]?.trim() ?? '',
    reporter: listOf(query.reporter)[0]?.trim() ?? '',
    createdWithinDays: dayChoice(createdWithinChoices, listOf(query.createdWithinDays)[0]),
    notUpdatedForDays: dayChoice(notUpdatedForChoices, listOf(query.notUpdatedForDays)[0]),
    order: queueOrders.find((order) => order === listOf(query.order)[0]) ?? 'RECENTLY_UPDATED',
  }
}

export function filterToApiQuery(filter: QueueFilter): QueryOf<'GET', '/api/queue'> {
  return {
    itService: [...filter.itServices].sort(),
    requestType: [...filter.requestTypes].sort(),
    workCategory: known(workCategories, filter.workCategories),
    status: known(statusCategories, filter.statuses),
    priority: known(priorities, filter.priorities),
    assignee: [
      ...(filter.assignees.me ? [ME] : []),
      ...(filter.assignees.unassigned ? [NOBODY] : []),
      ...[...filter.assignees.users].sort(),
    ],
    team: [...filter.teams].sort(),
    organization: [...filter.organizations].sort(),
    plan: [...filter.plans].sort(),
    sla: filter.sla === 'ANY' ? undefined : filter.sla,
    label: [...filter.labels].sort(),
    text: filter.text.trim() === '' ? undefined : filter.text.trim(),
    reporter: filter.reporter.trim() === '' ? undefined : filter.reporter.trim(),
    createdWithinDays: filter.createdWithinDays ?? undefined,
    notUpdatedForDays: filter.notUpdatedForDays ?? undefined,
    order: filter.order === 'RECENTLY_UPDATED' ? undefined : filter.order,
  }
}

export function filterToQuery(filter: QueueFilter): LocationQueryRaw {
  const query = filterToApiQuery(filter)
  return Object.fromEntries(
    Object.keys(query).map((key) => {
      const value: string | number | readonly string[] | null | undefined =
        query[key as keyof typeof query]
      return [
        key,
        value === undefined || value === null
          ? []
          : typeof value === 'object'
            ? [...value]
            : [String(value)],
      ]
    }),
  )
}

export function toSearchParams(filter: QueueFilter): string {
  const params = new URLSearchParams()
  for (const [key, values] of Object.entries(filterToQuery(filter))) {
    for (const value of values as string[]) params.append(key, value)
  }
  return params.toString()
}

export function sameFilter(a: QueueFilter, b: QueueFilter): boolean {
  return toSearchParams(a) === toSearchParams(b)
}
