import { useMutation, useQuery, useQueryClient } from '@tanstack/vue-query'
import { toValue, type MaybeRefOrGetter } from 'vue'
import { z } from 'zod'
import { getJson, remove, sendJson } from '@/shared/api/http'

const vendorSchema = z.object({ id: z.uuid(), name: z.string(), contact: z.string() })
const ticketSchema = z.object({ vendor: vendorSchema.nullable(), reference: z.string() })

export type Vendor = z.infer<typeof vendorSchema>
export interface VendorBody {
  name: string
  contact: string
}

export const VENDOR_NAME_LIMIT = 100
export const VENDOR_CONTACT_LIMIT = 500
export const REFERENCE_LIMIT = 100

const vendorsKey = ['vendors']

export function useVendors() {
  return useQuery({
    queryKey: vendorsKey,
    queryFn: () => getJson('/api/vendors', z.array(vendorSchema)),
  })
}

function useVendorMutation<T>(mutationFn: (input: T) => Promise<unknown>) {
  const queryClient = useQueryClient()
  return useMutation({
    mutationFn,
    onSuccess: () => queryClient.invalidateQueries({ queryKey: vendorsKey }),
  })
}

export function useAddVendor() {
  return useVendorMutation((body: VendorBody) =>
    sendJson('POST', '/api/vendors', body, vendorSchema),
  )
}

export function useChangeVendor() {
  return useVendorMutation(({ id, ...body }: VendorBody & { id: string }) =>
    sendJson('PUT', '/api/vendors/{id}', body, vendorSchema, { path: { id } }),
  )
}

export function useRemoveVendor() {
  return useVendorMutation((id: string) => remove('/api/vendors/{id}', { path: { id } }))
}

export function useVendorTicket(requestKey: MaybeRefOrGetter<string>) {
  return useQuery(() => ({
    queryKey: ['vendor-ticket', toValue(requestKey)],
    queryFn: () =>
      getJson('/api/requests/{key}/vendor', ticketSchema, {
        path: { key: toValue(requestKey) },
      }),
  }))
}

function useTicketMutation<T>(
  requestKey: MaybeRefOrGetter<string>,
  mutationFn: (input: T) => Promise<unknown>,
) {
  const queryClient = useQueryClient()
  return useMutation({
    mutationFn,
    onSuccess: () =>
      queryClient.invalidateQueries({ queryKey: ['vendor-ticket', toValue(requestKey)] }),
  })
}

export function useRecordVendorTicket(requestKey: MaybeRefOrGetter<string>) {
  return useTicketMutation(requestKey, (body: { vendorId: string; reference: string }) =>
    sendJson('PUT', '/api/requests/{key}/vendor', body, ticketSchema, {
      path: { key: toValue(requestKey) },
    }),
  )
}

export function useClearVendorTicket(requestKey: MaybeRefOrGetter<string>) {
  return useTicketMutation(requestKey, () =>
    remove('/api/requests/{key}/vendor', { path: { key: toValue(requestKey) } }),
  )
}
