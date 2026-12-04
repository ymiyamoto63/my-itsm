import { isOpen, type ServiceRequest } from '@/features/service-desk/request'

export const requestViews = ['mine', 'organization'] as const
export type RequestView = (typeof requestViews)[number]

export const progressFilters = ['all', 'open', 'done'] as const
export type ProgressFilter = (typeof progressFilters)[number]

export interface Viewer {
  id: string
  organizationIds: readonly string[]
}

export interface RequestFilter {
  view: RequestView
  organizationId: string | null
  progress: ProgressFilter
  text: string
}

export function involves(request: ServiceRequest, viewerId: string): boolean {
  return (
    request.reporter.id === viewerId ||
    request.participants.some((participant) => participant.id === viewerId)
  )
}

function sharedWithViewer(request: ServiceRequest, viewer: Viewer): boolean {
  return request.sharedWith !== null && viewer.organizationIds.includes(request.sharedWith.id)
}

export function inView(request: ServiceRequest, view: RequestView, viewer: Viewer): boolean {
  return view === 'mine' ? involves(request, viewer.id) : sharedWithViewer(request, viewer)
}

export function inProgress(request: ServiceRequest, progress: ProgressFilter): boolean {
  if (progress === 'all') return true
  return isOpen(request.status.category) === (progress === 'open')
}

function normalized(text: string): string {
  return text.normalize('NFKC').toLowerCase()
}

function matchesText(request: ServiceRequest, text: string): boolean {
  const terms = normalized(text).split(/\s+/).filter(Boolean)
  const haystack = normalized(
    [request.key, request.summary, request.reporter.displayName, request.requestTypeName].join(' '),
  )
  return terms.every((term) => haystack.includes(term))
}

export function inOrganization(request: ServiceRequest, organizationId: string | null): boolean {
  return organizationId === null || request.sharedWith?.id === organizationId
}

export function filterRequests(
  requests: readonly ServiceRequest[],
  filter: RequestFilter,
  viewer: Viewer,
): ServiceRequest[] {
  return requests.filter(
    (request) =>
      inView(request, filter.view, viewer) &&
      (filter.view === 'mine' || inOrganization(request, filter.organizationId)) &&
      inProgress(request, filter.progress) &&
      matchesText(request, filter.text),
  )
}

export function countIn(
  requests: readonly ServiceRequest[],
  matches: (request: ServiceRequest) => boolean,
): number {
  return requests.filter(matches).length
}

export function defaultSharing(
  organizations: readonly { id: string }[],
  remembered: string | null,
): string | null {
  const known = organizations.find((organization) => organization.id === remembered)
  return known?.id ?? organizations[0]?.id ?? null
}
