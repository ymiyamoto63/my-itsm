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
  plan: z.object({ id: z.uuid(), name: z.string(), description: z.string() }),
  options: z.array(
    z.object({ id: z.uuid(), name: z.string(), description: z.string(), added: z.boolean() }),
  ),
})
export type Contract = z.infer<typeof contractSchema>

export interface Period {
  startsOn: string
  endsOn: string | null
}

export interface Terms {
  planId: string
  optionIds: string[]
}

export interface NewContract extends Period, Terms {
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

export function useChangeTerms() {
  return useContractMutation(({ id, terms }: { id: string; terms: Terms }) =>
    sendJson('PUT', `/api/contracts/${encodeURIComponent(id)}/terms`, terms, contractSchema),
  )
}

const offeringSchema = z.object({
  plans: z.array(
    z.object({
      id: z.uuid(),
      name: z.string(),
      description: z.string(),
      optionIds: z.array(z.uuid()),
    }),
  ),
  options: z.array(z.object({ id: z.uuid(), name: z.string(), description: z.string() })),
})

export function useServiceOffering(serviceId: MaybeRefOrGetter<string>) {
  return useQuery(() => ({
    queryKey: ['services', toValue(serviceId), 'offering'],
    queryFn: () =>
      getJson(`/api/services/${encodeURIComponent(toValue(serviceId))}/offering`, offeringSchema),
    enabled: toValue(serviceId) !== '',
  }))
}

export function useDeleteContract() {
  return useContractMutation((id: string) => remove(`/api/contracts/${encodeURIComponent(id)}`))
}

const typeServiceSchema = z.object({
  service: z.object({ id: z.uuid(), name: z.string() }).nullable(),
  option: z.object({ id: z.uuid(), name: z.string() }).nullable(),
})

function typeServicePath(supportDeskKey: string, typeId: string) {
  return `/api/support-desks/${encodeURIComponent(supportDeskKey)}/request-types/${encodeURIComponent(typeId)}/service`
}

export function useRequestTypeService(
  supportDeskKey: MaybeRefOrGetter<string>,
  typeId: MaybeRefOrGetter<string>,
) {
  return useQuery(() => ({
    queryKey: ['request-type-service', toValue(supportDeskKey), toValue(typeId)],
    queryFn: () =>
      getJson(typeServicePath(toValue(supportDeskKey), toValue(typeId)), typeServiceSchema),
  }))
}

export function useAssignRequestTypeService(
  supportDeskKey: MaybeRefOrGetter<string>,
  typeId: MaybeRefOrGetter<string>,
) {
  const queryClient = useQueryClient()
  return useMutation({
    mutationFn: (body: { serviceId: string | null; optionId: string | null }) =>
      sendJson(
        'PUT',
        typeServicePath(toValue(supportDeskKey), toValue(typeId)),
        body,
        typeServiceSchema,
      ),
    onSuccess: (saved) => {
      queryClient.setQueryData(
        ['request-type-service', toValue(supportDeskKey), toValue(typeId)],
        saved,
      )
    },
  })
}

export function useSupportDeskServices(supportDeskKey: MaybeRefOrGetter<string>) {
  return useQuery(() => ({
    queryKey: ['contracts', 'services', 'support-desk'],
    queryFn: () =>
      getJson(
        '/api/services',
        z.array(
          z.object({
            id: z.uuid(),
            name: z.string(),
            supportDesk: z.object({ key: z.string(), name: z.string() }).nullable(),
          }),
        ),
      ),
    select: (services: { id: string; name: string; supportDesk: { key: string } | null }[]) =>
      services.filter((service) => service.supportDesk?.key === toValue(supportDeskKey)),
  }))
}

const intakeSchema = z.object({
  service: z.object({ id: z.uuid(), name: z.string() }).nullable(),
  contracts: z.array(
    z.object({
      party: z.object({ kind: z.enum(partyKinds), name: z.string() }),
      startsOn: z.iso.date(),
      endsOn: z.iso.date().nullable(),
      plan: z.string(),
      options: z.array(z.string()),
      applied: z.boolean(),
    }),
  ),
  appliedPlan: z.string().nullable(),
})

export function useRequestIntake(requestKey: MaybeRefOrGetter<string>) {
  return useQuery(() => ({
    queryKey: ['requests', toValue(requestKey), 'intake'],
    queryFn: () =>
      getJson(`/api/requests/${encodeURIComponent(toValue(requestKey))}/intake`, intakeSchema),
  }))
}

export function useMyContracts() {
  return useQuery({
    queryKey: ['contracts', 'mine'],
    queryFn: () => getJson('/api/contracts/mine', z.array(contractSchema)),
  })
}
