import type { LocationQuery, LocationQueryRaw } from 'vue-router'
import { workCategories, type WorkCategory } from '@/features/project'
import {
  priorities,
  statusCategories,
  type Priority,
  type StatusCategory,
} from '@/features/request'

export const slaConditions = ['ANY', 'AT_RISK', 'BREACHED'] as const
type SlaCondition = (typeof slaConditions)[number]

export interface QueueFilter {
  projects: string[]
  requestTypes: string[]
  workCategories: WorkCategory[]
  statuses: StatusCategory[]
  priorities: Priority[]
  assignees: { me: boolean; unassigned: boolean; users: string[] }
  sla: SlaCondition
  labels: string[]
  text: string
}

export const queueViews = ['MINE', 'UNASSIGNED', 'OPEN', 'DONE'] as const
export type QueueView = (typeof queueViews)[number]

const ME = 'me'
const NOBODY = 'none'
const openStatuses: StatusCategory[] = [
  'WAITING_FOR_SUPPORT',
  'IN_PROGRESS',
  'WAITING_FOR_CUSTOMER',
]

export function emptyFilter(): QueueFilter {
  return {
    projects: [],
    requestTypes: [],
    workCategories: [],
    statuses: [],
    priorities: [],
    assignees: { me: false, unassigned: false, users: [] },
    sla: 'ANY',
    labels: [],
    text: '',
  }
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

export const CUSTOM_VIEW = 'custom'

export function filterFromQuery(query: LocationQuery): QueueFilter {
  const assignees = listOf(query.assignee)
  const sla = listOf(query.sla)[0]
  return {
    projects: listOf(query.project),
    requestTypes: listOf(query.requestType),
    workCategories: known(workCategories, listOf(query.workCategory)),
    statuses: known(statusCategories, listOf(query.status)),
    priorities: known(priorities, listOf(query.priority)),
    assignees: {
      me: assignees.includes(ME),
      unassigned: assignees.includes(NOBODY),
      users: assignees.filter((token) => token !== ME && token !== NOBODY),
    },
    sla: slaConditions.find((condition) => condition === sla) ?? 'ANY',
    labels: listOf(query.label),
    text: listOf(query.text)[0]?.trim() ?? '',
  }
}

export function filterToQuery(filter: QueueFilter): LocationQueryRaw {
  return {
    project: [...filter.projects].sort(),
    requestType: [...filter.requestTypes].sort(),
    workCategory: known(workCategories, filter.workCategories),
    status: known(statusCategories, filter.statuses),
    priority: known(priorities, filter.priorities),
    assignee: [
      ...(filter.assignees.me ? [ME] : []),
      ...(filter.assignees.unassigned ? [NOBODY] : []),
      ...[...filter.assignees.users].sort(),
    ],
    sla: filter.sla === 'ANY' ? [] : [filter.sla],
    label: [...filter.labels].sort(),
    text: filter.text.trim() === '' ? [] : [filter.text.trim()],
  }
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
