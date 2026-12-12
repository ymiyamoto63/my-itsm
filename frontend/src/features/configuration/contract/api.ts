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
      getJson('/api/customer-companies/{id}/contracts', z.array(contractSchema), {
        path: { id: toValue(companyId) },
      }),
  }))
}

export function useServiceContracts(serviceId: MaybeRefOrGetter<string>) {
  return useQuery(() => ({
    queryKey: ['contracts', 'service', toValue(serviceId)],
    queryFn: () =>
      getJson('/api/service-catalog/{id}/contracts', z.array(contractSchema), {
        path: { id: toValue(serviceId) },
      }),
  }))
}

const partySchema = z.object({ kind: z.enum(partyKinds), id: z.uuid(), name: z.string() })

export function useContractParties() {
  return useQuery({
    queryKey: ['contracts', 'parties'],
    queryFn: () => getJson('/api/contract-parties', z.array(partySchema)),
  })
}

export function useContractableServices() {
  return useQuery({
    queryKey: ['contracts', 'services'],
    queryFn: () =>
      getJson('/api/service-catalog', z.array(z.object({ id: z.uuid(), name: z.string() }))),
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
    sendJson('PUT', '/api/contracts/{id}', period, contractSchema, { path: { id } }),
  )
}

export function useChangeTerms() {
  return useContractMutation(({ id, terms }: { id: string; terms: Terms }) =>
    sendJson('PUT', '/api/contracts/{id}/terms', terms, contractSchema, { path: { id } }),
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
      getJson('/api/service-catalog/{id}/offering', offeringSchema, {
        path: { id: toValue(serviceId) },
      }),
    enabled: toValue(serviceId) !== '',
  }))
}

export function useDeleteContract() {
  return useContractMutation((id: string) => remove('/api/contracts/{id}', { path: { id } }))
}

const typeOptionSchema = z.object({
  option: z.object({ id: z.uuid(), name: z.string() }).nullable(),
})

export function useRequestTypeOption(
  itServiceKey: MaybeRefOrGetter<string>,
  typeId: MaybeRefOrGetter<string>,
) {
  return useQuery(() => ({
    queryKey: ['request-type-option', toValue(itServiceKey), toValue(typeId)],
    queryFn: () =>
      getJson('/api/services/{key}/request-types/{typeId}/option', typeOptionSchema, {
        path: { key: toValue(itServiceKey), typeId: toValue(typeId) },
      }),
  }))
}

export function useAssignRequestTypeOption(
  itServiceKey: MaybeRefOrGetter<string>,
  typeId: MaybeRefOrGetter<string>,
) {
  const queryClient = useQueryClient()
  return useMutation({
    mutationFn: (body: { optionId: string | null }) =>
      sendJson('PUT', '/api/services/{key}/request-types/{typeId}/option', body, typeOptionSchema, {
        path: { key: toValue(itServiceKey), typeId: toValue(typeId) },
      }),
    onSuccess: (saved) => {
      queryClient.setQueryData(
        ['request-type-option', toValue(itServiceKey), toValue(typeId)],
        saved,
      )
    },
  })
}

export function useItServiceService(itServiceKey: MaybeRefOrGetter<string>) {
  return useQuery(() => ({
    queryKey: ['contracts', 'services', 'it-service'],
    queryFn: () =>
      getJson('/api/service-catalog', z.array(z.object({ id: z.uuid(), key: z.string() }))),
    select: (services: { id: string; key: string }[]) =>
      services.find((service) => service.key === toValue(itServiceKey)) ?? null,
  }))
}

const intakeSchema = z.object({
  service: z.object({ id: z.uuid(), name: z.string() }),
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
      getJson('/api/requests/{key}/intake', intakeSchema, { path: { key: toValue(requestKey) } }),
  }))
}

export function useMyContracts() {
  return useQuery({
    queryKey: ['contracts', 'mine'],
    queryFn: () => getJson('/api/contracts/mine', z.array(contractSchema)),
  })
}
