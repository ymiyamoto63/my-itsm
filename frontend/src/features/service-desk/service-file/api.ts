import { queryOptions, useMutation, useQuery, useQueryClient } from '@tanstack/vue-query'
import { toValue, type MaybeRefOrGetter } from 'vue'
import { z } from 'zod'
import { audiences } from '@/features/self-service/knowledge'
import { getJson, linkTo, remove, sendFile, sendJson } from '@/shared/api/http'

export type FileAudience = (typeof audiences)[number]

const fileStates = ['AWAITING_APPROVAL', 'PUBLISHED', 'DECLINED'] as const
export const fileKinds = ['DAILY_REPORT', 'MONTHLY_REPORT', 'MANUAL', 'OTHER'] as const
export type FileKind = (typeof fileKinds)[number]

const customerSchema = z.object({ kind: z.enum(['COMPANY', 'ORGANIZATION']), id: z.uuid() })
type FileCustomer = z.infer<typeof customerSchema>

const serviceFileSchema = z.object({
  id: z.uuid(),
  title: z.string(),
  kind: z.enum(fileKinds),
  fileName: z.string(),
  contentType: z.string(),
  size: z.number().int(),
  previewable: z.boolean(),
  audience: z.enum(audiences),
  customers: z.array(customerSchema),
  state: z.enum(fileStates),
  approvalRequest: z.string().nullable(),
  uploader: z.string().nullable(),
  uploadedAt: z.iso.datetime(),
  expiresAt: z.iso.datetime().nullable(),
})

export type ServiceFile = z.infer<typeof serviceFileSchema>

const uploadedSchema = z.object({ id: z.uuid() })

export interface ServiceFileInput {
  file: File
  title: string
  kind: FileKind
  audience: FileAudience
  customers: FileCustomer[]
  expiresAt: string | null
}

function filesKey(itServiceKey: string) {
  return ['itServices', itServiceKey, 'files']
}

function filesQuery(itServiceKey: string) {
  return queryOptions({
    queryKey: filesKey(itServiceKey),
    queryFn: () =>
      getJson('/api/services/{key}/files', z.array(serviceFileSchema), {
        path: { key: itServiceKey },
      }),
  })
}

export function useServiceFiles(itServiceKey: MaybeRefOrGetter<string>) {
  return useQuery(() => filesQuery(toValue(itServiceKey)))
}

export function fileUrl(itServiceKey: string, file: Pick<ServiceFile, 'id'>): string {
  return linkTo('/api/services/{key}/files/{id}', { path: { key: itServiceKey, id: file.id } })
}

export function previewUrl(itServiceKey: string, file: Pick<ServiceFile, 'id'>): string {
  return linkTo('/api/services/{key}/files/{id}/preview', {
    path: { key: itServiceKey, id: file.id },
  })
}

export function useUploadServiceFile(itServiceKey: MaybeRefOrGetter<string>) {
  const queryClient = useQueryClient()
  return useMutation({
    mutationFn: async (input: ServiceFileInput) => {
      const uploaded = await sendFile('/api/attachments', 'file', input.file, uploadedSchema)
      return sendJson(
        'POST',
        '/api/services/{key}/files',
        {
          attachmentId: uploaded.id,
          title: input.title,
          kind: input.kind,
          audience: input.audience,
          customers: input.audience === 'CUSTOMERS' ? input.customers : [],
          expiresAt: input.expiresAt,
        },
        serviceFileSchema,
        { path: { key: toValue(itServiceKey) } },
      )
    },
    onSuccess: () => queryClient.invalidateQueries({ queryKey: filesKey(toValue(itServiceKey)) }),
  })
}

export function useDeleteServiceFile(itServiceKey: MaybeRefOrGetter<string>) {
  const queryClient = useQueryClient()
  return useMutation({
    mutationFn: (id: string) =>
      remove('/api/services/{key}/files/{id}', { path: { key: toValue(itServiceKey), id } }),
    onSuccess: () => queryClient.invalidateQueries({ queryKey: filesKey(toValue(itServiceKey)) }),
  })
}
