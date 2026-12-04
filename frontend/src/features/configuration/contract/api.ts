import { useMutation, useQuery, useQueryClient } from '@tanstack/vue-query'
import { toValue, type MaybeRefOrGetter } from 'vue'
import { z } from 'zod'
import { getJson, remove, sendJson } from '@/shared/api/http'

const partyKinds = ['COMPANY', 'ORGANIZATION'] as const

const contractSchema = z.object({
  id: z.uuid(),
  service: z.object({ id: z.uuid(), name: z.string() }),
  party: z.object({ kind: z.enum(partyKinds), id: z.uuid(), name: z.string() }),
  startsOn: z.iso.date(),
  endsOn: z.iso.date().nullable(),
})
export type Contract = z.infer<typeof contractSchema>

export interface Period {
  startsOn: string
  endsOn: string | null
}

export interface NewContract extends Period {
  serviceId: string
  companyId?: string
  organizationId?: string
}

export function useCompanyContracts(companyId: MaybeRefOrGetter<string>) {
  return useQuery(() => ({
    queryKey: ['contracts', 'company', toValue(companyId)],
    queryFn: () =>
      getJson(
        `/api/customer-companies/${encodeURIComponent(toValue(companyId))}/contracts`,
        z.array(contractSchema),
      ),
  }))
}

export function useServiceContracts(serviceId: MaybeRefOrGetter<string>) {
  return useQuery(() => ({
    queryKey: ['contracts', 'service', toValue(serviceId)],
    queryFn: () =>
      getJson(
        `/api/services/${encodeURIComponent(toValue(serviceId))}/contracts`,
        z.array(contractSchema),
      ),
  }))
}

export function useContractableServices() {
  return useQuery({
    queryKey: ['contracts', 'services'],
    queryFn: () => getJson('/api/services', z.array(z.object({ id: z.uuid(), name: z.string() }))),
  })
}

function useContractMutation<T>(mutationFn: (input: T) => Promise<unknown>) {
  const queryClient = useQueryClient()
  return useMutation({
    mutationFn,
    onSuccess: () => queryClient.invalidateQueries({ queryKey: ['contracts'] }),
  })
}

export function useCreateContract() {
  return useContractMutation((contract: NewContract) =>
    sendJson('POST', '/api/contracts', contract, contractSchema),
  )
}

export function useChangeContract() {
  return useContractMutation(({ id, period }: { id: string; period: Period }) =>
    sendJson('PUT', `/api/contracts/${encodeURIComponent(id)}`, period, contractSchema),
  )
}

export function useDeleteContract() {
  return useContractMutation((id: string) => remove(`/api/contracts/${encodeURIComponent(id)}`))
}
