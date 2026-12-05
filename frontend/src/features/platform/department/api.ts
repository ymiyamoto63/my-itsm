import { queryOptions, useMutation, useQuery, useQueryClient } from '@tanstack/vue-query'
import { z } from 'zod'
import { getJson, remove, sendJson } from '@/shared/api/http'

const personSchema = z.object({ id: z.uuid(), displayName: z.string() })

const departmentSchema = z.object({
  id: z.uuid(),
  name: z.string(),
  head: personSchema.nullable(),
  members: z.array(personSchema),
})

export type Department = z.infer<typeof departmentSchema>
export interface DepartmentBody {
  name: string
  headId: string | null
  memberIds: string[]
}

export const DEPARTMENT_NAME_LIMIT = 100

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
        queryClient.invalidateQueries({ queryKey: ['supportDesks'] }),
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
    sendJson('PUT', `/api/departments/${id}`, body, departmentSchema),
  )
}

export function useDeleteDepartment() {
  return useDepartmentMutation((id: string) => remove(`/api/departments/${id}`))
}
