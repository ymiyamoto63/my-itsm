import { useMutation, useQuery, useQueryClient } from '@tanstack/vue-query'
import { z } from 'zod'
import { getJson, remove, sendJson } from '@/shared/api/http'

const settingSchema = z.object({
  sendAt: z.string(),
  assigned: z.boolean(),
  teamUnassigned: z.boolean(),
  sla: z.boolean(),
})

export type DigestSetting = z.infer<typeof settingSchema>

const digestKey = ['digest']

export function useDigest() {
  return useQuery({
    queryKey: digestKey,
    queryFn: () => getJson('/api/me/digest', z.object({ setting: settingSchema.nullable() })),
  })
}

function useDigestMutation<T>(mutationFn: (input: T) => Promise<unknown>) {
  const queryClient = useQueryClient()
  return useMutation({
    mutationFn,
    onSuccess: () => queryClient.invalidateQueries({ queryKey: digestKey }),
  })
}

export function useSaveDigest() {
  return useDigestMutation((setting: DigestSetting) =>
    sendJson('PUT', '/api/me/digest', setting, settingSchema),
  )
}

export function useStopDigest() {
  return useDigestMutation(() => remove('/api/me/digest'))
}
