import { queryOptions, useMutation, useQuery, useQueryClient } from '@tanstack/vue-query'
import { z } from 'zod'
import { getJson, sendBlob, sendJson } from '@/shared/api/http'

const brandingSchema = z.object({
  name: z.string(),
  color: z.enum(['INDIGO', 'BLUE', 'TEAL', 'GREEN', 'VIOLET', 'ROSE', 'SLATE']),
  logoUpdatedAt: z.iso.datetime().nullable(),
})
export type Branding = z.infer<typeof brandingSchema>
export const brandColors = brandingSchema.shape.color.options
export type BrandColor = Branding['color']

const brandingQuery = queryOptions({
  queryKey: ['branding'],
  queryFn: () => getJson('/api/branding', brandingSchema),
  staleTime: Infinity,
})

export function useBranding() {
  return useQuery(brandingQuery)
}

export function logoUrl(branding: Branding): string | null {
  return branding.logoUpdatedAt === null
    ? null
    : `/api/branding/logo?${new URLSearchParams({ v: branding.logoUpdatedAt }).toString()}`
}

function useBrandingChange<T>(change: (input: T) => Promise<Branding>) {
  const queryClient = useQueryClient()
  return useMutation({
    mutationFn: change,
    onSuccess: (branding) => {
      queryClient.setQueryData(brandingQuery.queryKey, branding)
    },
  })
}

export function useRename() {
  return useBrandingChange((name: string) =>
    sendJson('PUT', '/api/settings/branding', { name }, brandingSchema),
  )
}

export function useRecolor() {
  return useBrandingChange((color: BrandColor) =>
    sendJson('PUT', '/api/settings/branding/color', { color }, brandingSchema),
  )
}

export function useSetLogo() {
  return useBrandingChange((logo: File) =>
    sendBlob('PUT', '/api/settings/branding/logo', logo, brandingSchema),
  )
}

export function useRemoveLogo() {
  return useBrandingChange(() =>
    sendBlob('DELETE', '/api/settings/branding/logo', null, brandingSchema),
  )
}
