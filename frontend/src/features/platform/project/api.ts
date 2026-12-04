import {
  queryOptions,
  useMutation,
  useQueries,
  useQuery,
  useQueryClient,
} from '@tanstack/vue-query'
import { computed, toValue, type MaybeRefOrGetter } from 'vue'
import { z } from 'zod'
import { getJson, remove, sendJson } from '@/shared/api/http'

const projectSchema = z.object({
  id: z.uuid(),
  key: z.string(),
  name: z.string(),
  description: z.string(),
  portal: z.object({
    greeting: z.string(),
    color: z.enum(['BLUE', 'TEAL', 'GREEN', 'VIOLET', 'ROSE', 'AMBER']),
  }),
})

export const portalColors = projectSchema.shape.portal.shape.color.options
export type PortalColor = (typeof portalColors)[number]

export const workCategories = ['SERVICE_REQUEST', 'INCIDENT', 'PROBLEM', 'CHANGE'] as const
export type WorkCategory = (typeof workCategories)[number]

export const fieldKinds = [
  'SHORT_TEXT',
  'LONG_TEXT',
  'SELECT',
  'MULTI_SELECT',
  'DATE',
  'NUMBER',
  'CHECKBOX',
  'USER',
] as const
export type FieldKind = (typeof fieldKinds)[number]

export const requestTypeFieldKinds = fieldKinds.filter((kind) => kind !== 'USER')

export function hasOptions(kind: FieldKind): boolean {
  return kind === 'SELECT' || kind === 'MULTI_SELECT'
}

export function choicesOf(value: string): string[] {
  return value
    .split('\n')
    .map((choice) => choice.trim())
    .filter((choice) => choice !== '')
}

export function toggledChoice(value: string, option: string, options: string[]): string {
  const chosen = choicesOf(value)
  const next = chosen.includes(option)
    ? chosen.filter((choice) => choice !== option)
    : [...chosen, option]
  return options.filter((candidate) => next.includes(candidate)).join('\n')
}

export const CHECKED = 'true'

export function checkedValue(event: Event): string {
  return (event.target as HTMLInputElement).checked ? CHECKED : ''
}

const requestTypeSchema = z.object({
  id: z.uuid(),
  name: z.string(),
  description: z.string(),
  group: z.string(),
  workCategory: z.enum(workCategories),
  standardChange: z.boolean(),
  fields: z.array(
    z.object({
      id: z.uuid(),
      label: z.string(),
      kind: z.enum(fieldKinds),
      required: z.boolean(),
      options: z.array(z.string()),
      shownWhen: z.object({ field: z.number().int(), option: z.string() }).nullable(),
    }),
  ),
})

export const daysOfWeek = [
  'MONDAY',
  'TUESDAY',
  'WEDNESDAY',
  'THURSDAY',
  'FRIDAY',
  'SATURDAY',
  'SUNDAY',
] as const
export type DayOfWeek = (typeof daysOfWeek)[number]

const calendarSchema = z.object({
  timeZone: z.string(),
  workingHours: z.array(
    z.object({ day: z.enum(daysOfWeek), start: z.iso.time(), end: z.iso.time() }),
  ),
  holidays: z.array(z.object({ date: z.iso.date(), name: z.string() })),
})

export type Project = z.infer<typeof projectSchema>
export type BusinessCalendar = z.infer<typeof calendarSchema>
export type RequestType = z.infer<typeof requestTypeSchema>

export interface ProjectInput {
  key: string
  name: string
  description: string
}

export interface RequestTypeInput {
  name: string
  description: string
  group: string
  workCategory: WorkCategory
  standardChange: boolean
  fields: {
    id?: string
    label: string
    kind: FieldKind
    required: boolean
    options: string[]
    shownWhen: ShownWhen | null
  }[]
}

export interface ShownWhen {
  field: number
  option: string
}

const projectsQuery = queryOptions({
  queryKey: ['projects'],
  queryFn: () => getJson('/api/projects', z.array(projectSchema)),
})

function projectQuery(key: string) {
  return queryOptions({
    queryKey: ['projects', key],
    queryFn: () => getJson(`/api/projects/${encodeURIComponent(key)}`, projectSchema),
  })
}

function requestTypesQuery(key: string) {
  return queryOptions({
    queryKey: ['projects', key, 'request-types'],
    queryFn: () =>
      getJson(`/api/projects/${encodeURIComponent(key)}/request-types`, z.array(requestTypeSchema)),
    enabled: key !== '',
  })
}

function calendarQuery(key: string) {
  return queryOptions({
    queryKey: ['projects', key, 'calendar'],
    queryFn: () => getJson(`/api/projects/${encodeURIComponent(key)}/calendar`, calendarSchema),
  })
}

export function useProjects() {
  return useQuery(projectsQuery)
}

export function useProject(key: MaybeRefOrGetter<string>) {
  return useQuery(() => projectQuery(toValue(key)))
}

export const sharingKinds = ['ORGANIZATION', 'COMPANY'] as const

const sharingTargetSchema = z.object({
  kind: z.enum(sharingKinds),
  id: z.uuid(),
  name: z.string(),
})
export type SharingTarget = z.infer<typeof sharingTargetSchema>

export function useSharingTargets(key: MaybeRefOrGetter<string>) {
  return useQuery(() =>
    queryOptions({
      queryKey: ['projects', toValue(key), 'sharing-targets'],
      queryFn: () =>
        getJson(
          `/api/projects/${encodeURIComponent(toValue(key))}/sharing-targets`,
          z.array(sharingTargetSchema),
        ),
    }),
  )
}

export function useRequestTypes(key: MaybeRefOrGetter<string>) {
  return useQuery(() => requestTypesQuery(toValue(key)))
}

export function useRequestTypesOf(keys: MaybeRefOrGetter<string[]>) {
  return useQueries({
    queries: computed(() => toValue(keys).map((key) => requestTypesQuery(key))),
    combine: (results) =>
      toValue(keys).flatMap((project, index) =>
        (results[index]?.data ?? []).map((type) => ({ project, type })),
      ),
  })
}

export function useCreateProject() {
  const queryClient = useQueryClient()
  return useMutation({
    mutationFn: (input: ProjectInput) => sendJson('POST', '/api/projects', input, projectSchema),
    onSuccess: () => queryClient.invalidateQueries({ queryKey: projectsQuery.queryKey }),
  })
}

export function useUpdateProject(key: MaybeRefOrGetter<string>) {
  const queryClient = useQueryClient()
  return useMutation({
    mutationFn: (input: Omit<ProjectInput, 'key'>) =>
      sendJson('PUT', `/api/projects/${encodeURIComponent(toValue(key))}`, input, projectSchema),
    onSuccess: (project) => {
      queryClient.setQueryData(projectQuery(project.key).queryKey, project)
      return queryClient.invalidateQueries({ queryKey: projectsQuery.queryKey, exact: true })
    },
  })
}

export function useUpdatePortal(key: MaybeRefOrGetter<string>) {
  const queryClient = useQueryClient()
  return useMutation({
    mutationFn: (input: Project['portal']) =>
      sendJson(
        'PUT',
        `/api/projects/${encodeURIComponent(toValue(key))}/portal`,
        input,
        projectSchema,
      ),
    onSuccess: (project) => {
      queryClient.setQueryData(projectQuery(project.key).queryKey, project)
      return queryClient.invalidateQueries({ queryKey: projectsQuery.queryKey, exact: true })
    },
  })
}

export function useSaveRequestType(key: MaybeRefOrGetter<string>) {
  const queryClient = useQueryClient()
  return useMutation({
    mutationFn: ({ id, input }: { id: string | null; input: RequestTypeInput }) => {
      const base = `/api/projects/${encodeURIComponent(toValue(key))}/request-types`
      return id === null
        ? sendJson('POST', base, input, requestTypeSchema)
        : sendJson('PUT', `${base}/${id}`, input, requestTypeSchema)
    },
    onSuccess: () =>
      queryClient.invalidateQueries({ queryKey: requestTypesQuery(toValue(key)).queryKey }),
  })
}

export function useDeleteRequestType(key: MaybeRefOrGetter<string>) {
  const queryClient = useQueryClient()
  return useMutation({
    mutationFn: (id: string) =>
      remove(`/api/projects/${encodeURIComponent(toValue(key))}/request-types/${id}`),
    onSuccess: () =>
      queryClient.invalidateQueries({ queryKey: requestTypesQuery(toValue(key)).queryKey }),
  })
}

export function useBusinessCalendar(key: MaybeRefOrGetter<string>) {
  return useQuery(() => calendarQuery(toValue(key)))
}

export function useSaveBusinessCalendar(key: MaybeRefOrGetter<string>) {
  const queryClient = useQueryClient()
  return useMutation({
    mutationFn: (input: BusinessCalendar) =>
      sendJson(
        'PUT',
        `/api/projects/${encodeURIComponent(toValue(key))}/calendar`,
        input,
        calendarSchema,
      ),
    onSuccess: (calendar) => {
      queryClient.setQueryData(calendarQuery(toValue(key)).queryKey, calendar)
    },
  })
}
