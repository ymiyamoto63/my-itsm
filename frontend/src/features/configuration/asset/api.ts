import { queryOptions, useMutation, useQuery, useQueryClient } from '@tanstack/vue-query'
import { toValue, type MaybeRefOrGetter } from 'vue'
import { z } from 'zod'
import { customerScopeKinds } from '@/features/platform/it-service'
import { requestSchema } from '@/features/service-desk/request'
import { getJson, remove, sendJson } from '@/shared/api/http'
import type { ImportRow } from './asset-import'

const assetTypeSchema = z.object({
  id: z.uuid(),
  name: z.string(),
  attributes: z.array(z.string()),
})
export type AssetType = z.infer<typeof assetTypeSchema>

const assetSchema = z.object({
  id: z.uuid(),
  type: z.object({ id: z.uuid(), name: z.string() }),
  name: z.string(),
  owner: z.object({ id: z.uuid(), displayName: z.string(), email: z.string() }).nullable(),
  customer: z
    .object({ kind: z.enum(customerScopeKinds), id: z.uuid(), name: z.string() })
    .nullable(),
  attributes: z.array(z.object({ name: z.string(), value: z.string() })),
  createdAt: z.iso.datetime(),
  updatedAt: z.iso.datetime(),
})
export type Asset = z.infer<typeof assetSchema>

const myAssetSchema = z.object({
  id: z.uuid(),
  typeName: z.string(),
  name: z.string(),
  customer: z
    .object({ kind: z.enum(customerScopeKinds), id: z.uuid(), name: z.string() })
    .nullable(),
  userName: z.string().nullable(),
  attributes: z.array(z.object({ name: z.string(), value: z.string() })),
})

const myAssetsQuery = queryOptions({
  queryKey: ['assets', 'mine'],
  queryFn: () => getJson('/api/assets/mine', z.array(myAssetSchema)),
})

export function useMyAssets() {
  return useQuery(myAssetsQuery)
}

const linkedAssetSchema = z.object({ id: z.uuid(), name: z.string(), typeName: z.string() })

export const assetRelationKinds = ['DEPENDS_ON', 'RUNS_ON', 'PART_OF'] as const
export type AssetRelationKind = (typeof assetRelationKinds)[number]

const relationSchema = z.object({
  id: z.uuid(),
  kind: z.enum(assetRelationKinds),
  from: linkedAssetSchema,
  to: linkedAssetSchema,
})

export const RELATION_LIMIT = 50
export const SERVICE_ASSET_LIMIT = 100
export const IMPACT_DEPTH = 10
export const IMPACT_LISTED = 200

const supportedServiceSchema = z.object({
  id: z.uuid(),
  name: z.string(),
  tier: z.enum(['TIER_1', 'TIER_2', 'TIER_3', 'TIER_4']),
})

export interface AssetInput {
  typeId: string
  name: string
  owner: string | null
  customer: AssetCustomer | null
  attributes: Record<string, string>
}

export interface AssetCustomer {
  kind: (typeof customerScopeKinds)[number]
  id: string
}

export interface AssetTypeInput {
  name: string
  attributes: string[]
}

export interface AssetSearch {
  query: string
  typeId: string | null
}

const assetTypesQuery = queryOptions({
  queryKey: ['asset-types'],
  queryFn: () => getJson('/api/asset-types', z.array(assetTypeSchema)),
})

function assetsQuery(search: AssetSearch) {
  return queryOptions({
    queryKey: ['assets', 'search', search.query, search.typeId],
    queryFn: () =>
      getJson('/api/assets', z.array(assetSchema), {
        query: { q: search.query, type: search.typeId ?? undefined },
      }),
  })
}

function assetQuery(id: string) {
  return queryOptions({
    queryKey: ['assets', id],
    queryFn: () => getJson('/api/assets/{id}', assetSchema, { path: { id } }),
  })
}

function assetRequestsQuery(id: string) {
  return queryOptions({
    queryKey: ['assets', id, 'requests'],
    queryFn: () => getJson('/api/assets/{id}/requests', z.array(requestSchema), { path: { id } }),
  })
}

function assetRelationsQuery(id: string) {
  return queryOptions({
    queryKey: ['assets', id, 'relations'],
    queryFn: () => getJson('/api/assets/{id}/relations', z.array(relationSchema), { path: { id } }),
  })
}

const impactSchema = z.object({
  assets: z.array(linkedAssetSchema.extend({ distance: z.number().int() })),
  truncated: z.boolean(),
  services: z.array(supportedServiceSchema),
})

export function useAssetImpact(id: MaybeRefOrGetter<string>) {
  return useQuery(() => ({
    queryKey: ['assets', toValue(id), 'impact'],
    queryFn: () => getJson('/api/assets/{id}/impact', impactSchema, { path: { id: toValue(id) } }),
  }))
}

function requestAssetsQuery(key: string) {
  return queryOptions({
    queryKey: ['assets', 'of-request', key],
    queryFn: () =>
      getJson('/api/requests/{key}/assets', z.array(linkedAssetSchema), { path: { key } }),
  })
}

export function useAssetTypes() {
  return useQuery(assetTypesQuery)
}

export function useAssets(search: MaybeRefOrGetter<AssetSearch>) {
  return useQuery(() => assetsQuery(toValue(search)))
}

export function useAsset(id: MaybeRefOrGetter<string | undefined>) {
  return useQuery(() => {
    const current = toValue(id)
    return { ...assetQuery(current ?? ''), enabled: current !== undefined }
  })
}

export function useAssetRequests(id: MaybeRefOrGetter<string>) {
  return useQuery(() => assetRequestsQuery(toValue(id)))
}

export function useAssetRelations(id: MaybeRefOrGetter<string>) {
  return useQuery(() => assetRelationsQuery(toValue(id)))
}

export function useRelateAsset(id: MaybeRefOrGetter<string>) {
  return useInvalidating(
    (input: { targetId: string; kind: AssetRelationKind }) =>
      sendJson('POST', '/api/assets/{id}/relations', input, relationSchema, {
        path: { id: toValue(id) },
      }),
    'assets',
  )
}

export function useUnrelateAsset(id: MaybeRefOrGetter<string>) {
  return useInvalidating(
    (relationId: string) =>
      remove('/api/assets/{id}/relations/{relationId}', { path: { id: toValue(id), relationId } }),
    'assets',
  )
}

export function useAssetServices(id: MaybeRefOrGetter<string>) {
  return useQuery(() => ({
    queryKey: ['assets', toValue(id), 'services'],
    queryFn: () =>
      getJson('/api/assets/{id}/services', z.array(supportedServiceSchema), {
        path: { id: toValue(id) },
      }),
  }))
}

export function useServiceAssets(serviceId: MaybeRefOrGetter<string>) {
  return useQuery(() => ({
    queryKey: ['assets', 'of-service', toValue(serviceId)],
    queryFn: () =>
      getJson('/api/service-catalog/{id}/assets', z.array(linkedAssetSchema), {
        path: { id: toValue(serviceId) },
      }),
  }))
}

export function useLinkServiceAssets(serviceId: MaybeRefOrGetter<string>) {
  return useInvalidating(
    (assetIds: string[]) =>
      sendJson(
        'PUT',
        '/api/service-catalog/{id}/assets',
        { assetIds },
        z.array(linkedAssetSchema),
        { path: { id: toValue(serviceId) } },
      ),
    'assets',
  )
}

export function useRequestAssets(key: MaybeRefOrGetter<string>) {
  return useQuery(() => requestAssetsQuery(toValue(key)))
}

function useInvalidating<T, R>(mutationFn: (input: T) => Promise<R>, prefix: string) {
  const queryClient = useQueryClient()
  return useMutation({
    mutationFn,
    onSuccess: () => queryClient.invalidateQueries({ queryKey: [prefix] }),
  })
}

export function useSaveAsset() {
  return useInvalidating(
    ({ id, input }: { id: string | null; input: AssetInput }) =>
      id === null
        ? sendJson('POST', '/api/assets', input, assetSchema)
        : sendJson('PUT', '/api/assets/{id}', input, assetSchema, { path: { id } }),
    'assets',
  )
}

export function useDeleteAsset() {
  return useInvalidating((id: string) => remove('/api/assets/{id}', { path: { id } }), 'assets')
}

export function useLinkAssets(key: MaybeRefOrGetter<string>) {
  return useInvalidating(
    (assetIds: string[]) =>
      sendJson('PUT', '/api/requests/{key}/assets', { assetIds }, z.array(linkedAssetSchema), {
        path: { key: toValue(key) },
      }),
    'assets',
  )
}

export function useSaveAssetType() {
  return useInvalidating(
    ({ id, input }: { id: string | null; input: AssetTypeInput }) =>
      id === null
        ? sendJson('POST', '/api/asset-types', input, assetTypeSchema)
        : sendJson('PUT', '/api/asset-types/{id}', input, assetTypeSchema, { path: { id } }),
    'asset-types',
  )
}

export function useDeleteAssetType() {
  return useInvalidating(
    (id: string) => remove('/api/asset-types/{id}', { path: { id } }),
    'asset-types',
  )
}

const importProblems = [
  'UNKNOWN_TYPE',
  'NAME_MISSING',
  'NAME_TOO_LONG',
  'TWO_CUSTOMERS',
  'UNKNOWN_CUSTOMER',
  'UNKNOWN_ATTRIBUTE',
  'VALUE_TOO_LONG',
  'UNKNOWN_OWNER',
  'OWNER_OUTSIDE_CUSTOMER',
  'DUPLICATE_IN_FILE',
  'NAME_TAKEN',
] as const

const importResultSchema = z.object({
  rows: z.number(),
  imported: z.number(),
  problems: z.array(z.object({ row: z.number(), problem: z.enum(importProblems) })),
})
export type ImportResult = z.infer<typeof importResultSchema>

export function useCheckAssetImport() {
  return useMutation({
    mutationFn: (rows: ImportRow[]) =>
      sendJson('POST', '/api/assets/import/check', { rows }, importResultSchema),
  })
}

export function useApplyAssetImport() {
  return useInvalidating(
    (rows: ImportRow[]) => sendJson('POST', '/api/assets/import', { rows }, importResultSchema),
    'assets',
  )
}
