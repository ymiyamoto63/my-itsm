import { queryOptions, useMutation, useQuery, useQueryClient } from '@tanstack/vue-query'
import { toValue, type MaybeRefOrGetter } from 'vue'
import { z } from 'zod'
import { getJson, sendJson } from '@/shared/api/http'

const requestStatuses = [
  'WAITING_FOR_SUPPORT',
  'IN_PROGRESS',
  'WAITING_FOR_CUSTOMER',
  'RESOLVED',
  'CLOSED',
] as const
export type RequestStatus = (typeof requestStatuses)[number]

const requestSchema = z.object({
  key: z.string(),
  projectKey: z.string(),
  requestTypeId: z.uuid().nullable(),
  requestTypeName: z.string(),
  summary: z.string(),
  details: z.string(),
  answers: z.array(z.object({ fieldId: z.uuid(), label: z.string(), value: z.string() })),
  status: z.enum(requestStatuses),
  createdAt: z.iso.datetime(),
})

export type ServiceRequest = z.infer<typeof requestSchema>

export interface RequestInput {
  requestTypeId: string
  summary: string
  details: string
  answers: Record<string, string>
}

const myRequestsQuery = queryOptions({
  queryKey: ['requests', 'mine'],
  queryFn: () => getJson('/api/requests/mine', z.array(requestSchema)),
})

function requestQuery(key: string) {
  return queryOptions({
    queryKey: ['requests', key],
    queryFn: () => getJson(`/api/requests/${encodeURIComponent(key)}`, requestSchema),
  })
}

export function useMyRequests() {
  return useQuery(myRequestsQuery)
}

export function useRequest(key: MaybeRefOrGetter<string>) {
  return useQuery(() => requestQuery(toValue(key)))
}

export function useSubmitRequest(projectKey: MaybeRefOrGetter<string>) {
  const queryClient = useQueryClient()
  return useMutation({
    mutationFn: (input: RequestInput) =>
      sendJson(
        'POST',
        `/api/projects/${encodeURIComponent(toValue(projectKey))}/requests`,
        input,
        requestSchema,
      ),
    onSuccess: (request) => {
      queryClient.setQueryData(requestQuery(request.key).queryKey, request)
      return queryClient.invalidateQueries({ queryKey: myRequestsQuery.queryKey })
    },
  })
}
