import { useMutation, useQuery, useQueryClient } from '@tanstack/vue-query'
import { toValue, type MaybeRefOrGetter } from 'vue'
import { z } from 'zod'
import { getJson, sendJson } from '@/shared/api/http'

export const weekDays = [
  'MONDAY',
  'TUESDAY',
  'WEDNESDAY',
  'THURSDAY',
  'FRIDAY',
  'SATURDAY',
  'SUNDAY',
] as const

export const MAX_WINDOWS = 14

const windowSchema = z.object({ day: z.enum(weekDays), start: z.string(), end: z.string() })
export type MaintenanceWindow = z.infer<typeof windowSchema>

const windowsSchema = z.object({ windows: z.array(windowSchema) })

const affectedSchema = z.array(
  z.object({
    id: z.uuid(),
    name: z.string(),
    windows: z.array(windowSchema),
    fits: z.boolean().nullable(),
  }),
)

export function shortTime(time: string): string {
  return time.slice(0, 5)
}

const companyKey = (companyId: string) => ['maintenance-windows', 'company', companyId]

export function useCompanyMaintenanceWindows(companyId: MaybeRefOrGetter<string>) {
  return useQuery(() => ({
    queryKey: companyKey(toValue(companyId)),
    queryFn: () =>
      getJson('/api/customer-companies/{id}/maintenance-windows', windowsSchema, {
        path: { id: toValue(companyId) },
      }),
  }))
}

export function useSaveCompanyMaintenanceWindows(companyId: MaybeRefOrGetter<string>) {
  const queryClient = useQueryClient()
  return useMutation({
    mutationFn: (windows: MaintenanceWindow[]) =>
      sendJson(
        'PUT',
        '/api/customer-companies/{id}/maintenance-windows',
        { windows },
        windowsSchema,
        {
          path: { id: toValue(companyId) },
        },
      ),
    onSuccess: (saved) => {
      queryClient.setQueryData(companyKey(toValue(companyId)), saved)
      return queryClient.invalidateQueries({ queryKey: ['maintenance-windows', 'request'] })
    },
  })
}

export function useAffectedMaintenanceWindows(
  requestKey: MaybeRefOrGetter<string>,
  plan: MaybeRefOrGetter<{ start: string; end: string } | null>,
) {
  return useQuery(() => {
    const current = toValue(plan)
    return {
      queryKey: [
        'maintenance-windows',
        'request',
        toValue(requestKey),
        current?.start ?? '',
        current?.end ?? '',
      ],
      queryFn: () =>
        getJson('/api/requests/{key}/maintenance-windows', affectedSchema, {
          path: { key: toValue(requestKey) },
        }),
    }
  })
}
