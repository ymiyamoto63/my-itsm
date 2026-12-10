import { toValue, type MaybeRefOrGetter } from 'vue'
import { queryOptions, useMutation, useQuery, useQueryClient } from '@tanstack/vue-query'
import { z } from 'zod'
import { getJson, linkTo, remove, sendFile, sendJson } from '@/shared/api/http'

export const departmentRoles = ['LEAD', 'REGULAR', 'CONTRACT'] as const
export type DepartmentRole = (typeof departmentRoles)[number]

const memberSchema = z.object({
  id: z.uuid(),
  displayName: z.string(),
  role: z.enum(departmentRoles),
})

const departmentSchema = z.object({
  id: z.uuid(),
  name: z.string(),
  administersSystem: z.boolean(),
  portalUrl: z.string().nullable(),
  members: z.array(memberSchema),
})

export type Department = z.infer<typeof departmentSchema>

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

export type BusinessCalendar = z.infer<typeof calendarSchema>

function calendarQuery(id: string) {
  return queryOptions({
    queryKey: ['departments', id, 'calendar'],
    queryFn: () => getJson('/api/departments/{id}/calendar', calendarSchema, { path: { id } }),
  })
}

export function useDepartmentCalendar(id: MaybeRefOrGetter<string>) {
  return useQuery(() => calendarQuery(toValue(id)))
}

export function useSaveDepartmentCalendar(id: MaybeRefOrGetter<string>) {
  const queryClient = useQueryClient()
  return useMutation({
    mutationFn: (input: BusinessCalendar) =>
      sendJson('PUT', '/api/departments/{id}/calendar', input, calendarSchema, {
        path: { id: toValue(id) },
      }),
    onSuccess: (calendar) => {
      queryClient.setQueryData(calendarQuery(toValue(id)).queryKey, calendar)
    },
  })
}
export interface DepartmentBody {
  name: string
  portalUrl: string | null
  members: { userId: string; role: DepartmentRole }[]
}

export function bodyOf(department: Department): DepartmentBody {
  return {
    name: department.name,
    portalUrl: department.portalUrl,
    members: department.members.map((member) => ({ userId: member.id, role: member.role })),
  }
}

export function rolesOf(department: { administersSystem: boolean }): readonly DepartmentRole[] {
  return department.administersSystem ? ['LEAD', 'REGULAR'] : departmentRoles
}

export interface DepartmentStaff {
  id: string
  displayName: string
}

export function membersOf(
  departments: readonly Department[],
  departmentId: string | null | undefined,
): DepartmentStaff[] {
  return staffWhere(departments, (department) => department.id === departmentId)
}

export function handlersOf(
  departments: readonly Department[],
  departmentId: string | null | undefined,
): DepartmentStaff[] {
  return staffWhere(
    departments,
    (department, member) =>
      department.id === departmentId || (department.administersSystem && member.role === 'LEAD'),
  )
}

function staffWhere(
  departments: readonly Department[],
  included: (department: Department, member: Department['members'][number]) => boolean,
): DepartmentStaff[] {
  const staff = new Map<string, DepartmentStaff>()
  for (const department of departments) {
    for (const member of department.members) {
      if (included(department, member)) {
        staff.set(member.id, { id: member.id, displayName: member.displayName })
      }
    }
  }
  return [...staff.values()].sort((a, b) => a.displayName.localeCompare(b.displayName, 'ja'))
}

export const DEPARTMENT_NAME_LIMIT = 100
export const PORTAL_URL_LIMIT = 2000

export function isPortalUrl(text: string): boolean {
  const trimmed = text.trim()
  if (trimmed === '') return true
  if (trimmed.length > PORTAL_URL_LIMIT || !URL.canParse(trimmed)) return false
  const url = new URL(trimmed)
  return (
    (url.protocol === 'https:' || url.protocol === 'http:') &&
    url.hostname !== '' &&
    url.username === '' &&
    url.password === ''
  )
}

export function portalUrlOf(text: string): string | null {
  const trimmed = text.trim()
  return trimmed === '' ? null : trimmed
}

const departmentsQuery = queryOptions({
  queryKey: ['departments'],
  queryFn: () => getJson('/api/departments', z.array(departmentSchema)),
})

export function useDepartments() {
  return useQuery(departmentsQuery)
}

function useDepartmentMutation<T>(mutationFn: (input: T) => Promise<unknown>) {
  const queryClient = useQueryClient()
  return useMutation({
    mutationFn,
    onSuccess: () =>
      Promise.all([
        queryClient.invalidateQueries({ queryKey: ['departments'] }),
        queryClient.invalidateQueries({ queryKey: ['itServices'] }),
      ]),
  })
}

export function useCreateDepartment() {
  return useDepartmentMutation((body: DepartmentBody) =>
    sendJson('POST', '/api/departments', body, departmentSchema),
  )
}

export function useChangeDepartment() {
  return useDepartmentMutation(({ id, ...body }: DepartmentBody & { id: string }) =>
    sendJson('PUT', '/api/departments/{id}', body, departmentSchema, { path: { id } }),
  )
}

export function useDeleteDepartment() {
  return useDepartmentMutation((id: string) => remove('/api/departments/{id}', { path: { id } }))
}

export function canManage(department: Department, user: { id: string; role: string }): boolean {
  return (
    user.role === 'ADMIN' ||
    department.members.some((member) => member.id === user.id && member.role === 'LEAD')
  )
}

const documentSchema = z.object({
  id: z.uuid(),
  title: z.string(),
  fileName: z.string(),
  contentType: z.string(),
  size: z.number(),
  readable: z.boolean(),
  uploadedBy: z.string().nullable(),
  uploadedAt: z.string(),
})

export type DepartmentDocument = z.infer<typeof documentSchema>

export const DOCUMENT_TITLE_LIMIT = 200
export const DOCUMENT_MAX_BYTES = 10 * 1024 * 1024

function documentsQuery(id: string) {
  return queryOptions({
    queryKey: ['departments', id, 'documents'],
    queryFn: () =>
      getJson('/api/departments/{id}/documents', z.array(documentSchema), { path: { id } }),
  })
}

export function useDepartmentDocuments(id: MaybeRefOrGetter<string>) {
  return useQuery(() => documentsQuery(toValue(id)))
}

export function useAddDocument(id: MaybeRefOrGetter<string>) {
  const queryClient = useQueryClient()
  return useMutation({
    mutationFn: ({ file, title }: { file: File; title: string }) =>
      sendFile('/api/departments/{id}/documents', 'file', file, documentSchema, {
        path: { id: toValue(id) },
        query: { title },
      }),
    onSuccess: () =>
      queryClient.invalidateQueries({ queryKey: documentsQuery(toValue(id)).queryKey }),
  })
}

export function useDeleteDocument(id: MaybeRefOrGetter<string>) {
  const queryClient = useQueryClient()
  return useMutation({
    mutationFn: (documentId: string) =>
      remove('/api/departments/{id}/documents/{documentId}', {
        path: { id: toValue(id), documentId },
      }),
    onSuccess: () =>
      queryClient.invalidateQueries({ queryKey: documentsQuery(toValue(id)).queryKey }),
  })
}

export function documentLink(departmentId: string, documentId: string): string {
  return linkTo('/api/departments/{id}/documents/{documentId}', {
    path: { id: departmentId, documentId },
  })
}

export function canReadDocuments(
  department: Department,
  user: { id: string; role: string },
): boolean {
  return user.role === 'ADMIN' || department.members.some((member) => member.id === user.id)
}

export function canShareDocuments(
  department: Department,
  user: { id: string; role: string },
): boolean {
  return (
    user.role === 'ADMIN' ||
    department.members.some((member) => member.id === user.id && member.role !== 'CONTRACT')
  )
}
