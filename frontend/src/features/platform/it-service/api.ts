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

const itServiceSchema = z.object({
  id: z.uuid(),
  key: z.string(),
  name: z.string(),
  description: z.string(),
  departmentId: z.uuid().nullable(),
  portal: z.object({
    greeting: z.string(),
    color: z.enum(['BLUE', 'TEAL', 'GREEN', 'VIOLET', 'ROSE', 'AMBER']),
  }),
})

export const portalColors = itServiceSchema.shape.portal.shape.color.options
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

export type ItService = z.infer<typeof itServiceSchema>
export type BusinessCalendar = z.infer<typeof calendarSchema>
export type RequestType = z.infer<typeof requestTypeSchema>

export interface ItServiceInput {
  key: string
  name: string
  description: string
  departmentId: string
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

const itServicesQuery = queryOptions({
  queryKey: ['itServices'],
  queryFn: () => getJson('/api/services', z.array(itServiceSchema)),
})

function itServiceQuery(key: string) {
  return queryOptions({
    queryKey: ['itServices', key],
    queryFn: () => getJson(`/api/services/${encodeURIComponent(key)}`, itServiceSchema),
  })
}

function requestTypesQuery(key: string) {
  return queryOptions({
    queryKey: ['itServices', key, 'request-types'],
    queryFn: () =>
      getJson(`/api/services/${encodeURIComponent(key)}/request-types`, z.array(requestTypeSchema)),
    enabled: key !== '',
  })
}

function calendarQuery(key: string) {
  return queryOptions({
    queryKey: ['itServices', key, 'calendar'],
    queryFn: () => getJson(`/api/services/${encodeURIComponent(key)}/calendar`, calendarSchema),
  })
}

export function useItServices() {
  return useQuery(itServicesQuery)
}

export function useItService(key: MaybeRefOrGetter<string>) {
  return useQuery(() => itServiceQuery(toValue(key)))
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
      queryKey: ['itServices', toValue(key), 'sharing-targets'],
      queryFn: () =>
        getJson(
          `/api/services/${encodeURIComponent(toValue(key))}/sharing-targets`,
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
      toValue(keys).flatMap((itService, index) =>
        (results[index]?.data ?? []).map((type) => ({ itService, type })),
      ),
  })
}

export function useCreateItService() {
  const queryClient = useQueryClient()
  return useMutation({
    mutationFn: (input: ItServiceInput) =>
      sendJson('POST', '/api/services', input, itServiceSchema),
    onSuccess: () => queryClient.invalidateQueries({ queryKey: itServicesQuery.queryKey }),
  })
}

export function useUpdateItService(key: MaybeRefOrGetter<string>) {
  const queryClient = useQueryClient()
  return useMutation({
    mutationFn: (input: Omit<ItServiceInput, 'key'>) =>
      sendJson('PUT', `/api/services/${encodeURIComponent(toValue(key))}`, input, itServiceSchema),
    onSuccess: (itService) => {
      queryClient.setQueryData(itServiceQuery(itService.key).queryKey, itService)
      return queryClient.invalidateQueries({ queryKey: itServicesQuery.queryKey, exact: true })
    },
  })
}

export function useUpdatePortal(key: MaybeRefOrGetter<string>) {
  const queryClient = useQueryClient()
  return useMutation({
    mutationFn: (input: ItService['portal']) =>
      sendJson(
        'PUT',
        `/api/services/${encodeURIComponent(toValue(key))}/portal`,
        input,
        itServiceSchema,
      ),
    onSuccess: (itService) => {
      queryClient.setQueryData(itServiceQuery(itService.key).queryKey, itService)
      return queryClient.invalidateQueries({ queryKey: itServicesQuery.queryKey, exact: true })
    },
  })
}

export function useSaveRequestType(key: MaybeRefOrGetter<string>) {
  const queryClient = useQueryClient()
  return useMutation({
    mutationFn: ({ id, input }: { id: string | null; input: RequestTypeInput }) => {
      const base = `/api/services/${encodeURIComponent(toValue(key))}/request-types`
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
      remove(`/api/services/${encodeURIComponent(toValue(key))}/request-types/${id}`),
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
        `/api/services/${encodeURIComponent(toValue(key))}/calendar`,
        input,
        calendarSchema,
      ),
    onSuccess: (calendar) => {
      queryClient.setQueryData(calendarQuery(toValue(key)).queryKey, calendar)
    },
  })
}
