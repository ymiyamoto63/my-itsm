import { queryOptions, useMutation, useQuery, useQueryClient } from '@tanstack/vue-query'
import { toValue, type MaybeRefOrGetter } from 'vue'
import { z } from 'zod'
import { customerScopeKinds } from '@/features/platform/it-service'
import { requestSchema } from '@/features/service-desk/request'
import { getJson, remove, sendJson } from '@/shared/api/http'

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
export type MyAsset = z.infer<typeof myAssetSchema>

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

const serviceAssetsPath = (id: string) => `/api/service-catalog/${encodeURIComponent(id)}/assets`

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

const assetPath = (id: string) => `/api/assets/${encodeURIComponent(id)}`
const requestAssetsPath = (key: string) => `/api/requests/${encodeURIComponent(key)}/assets`

const assetTypesQuery = queryOptions({
  queryKey: ['asset-types'],
  queryFn: () => getJson('/api/asset-types', z.array(assetTypeSchema)),
})

function assetsQuery(search: AssetSearch) {
  const params = new URLSearchParams({ q: search.query })
  if (search.typeId !== null) params.set('type', search.typeId)
  return queryOptions({
    queryKey: ['assets', 'search', search.query, search.typeId],
    queryFn: () => getJson(`/api/assets?${params.toString()}`, z.array(assetSchema)),
  })
}

function assetQuery(id: string) {
  return queryOptions({
    queryKey: ['assets', id],
    queryFn: () => getJson(assetPath(id), assetSchema),
  })
}

function assetRequestsQuery(id: string) {
  return queryOptions({
    queryKey: ['assets', id, 'requests'],
    queryFn: () => getJson(`${assetPath(id)}/requests`, z.array(requestSchema)),
  })
}

function assetRelationsQuery(id: string) {
  return queryOptions({
    queryKey: ['assets', id, 'relations'],
    queryFn: () => getJson(`${assetPath(id)}/relations`, z.array(relationSchema)),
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
    queryFn: () => getJson(`${assetPath(toValue(id))}/impact`, impactSchema),
  }))
}

function requestAssetsQuery(key: string) {
  return queryOptions({
    queryKey: ['assets', 'of-request', key],
    queryFn: () => getJson(requestAssetsPath(key), z.array(linkedAssetSchema)),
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
      sendJson('POST', `${assetPath(toValue(id))}/relations`, input, relationSchema),
    'assets',
  )
}

export function useUnrelateAsset(id: MaybeRefOrGetter<string>) {
  return useInvalidating(
    (relationId: string) =>
      remove(`${assetPath(toValue(id))}/relations/${encodeURIComponent(relationId)}`),
    'assets',
  )
}

export function useAssetServices(id: MaybeRefOrGetter<string>) {
  return useQuery(() => ({
    queryKey: ['assets', toValue(id), 'services'],
    queryFn: () => getJson(`${assetPath(toValue(id))}/services`, z.array(supportedServiceSchema)),
  }))
}

export function useServiceAssets(serviceId: MaybeRefOrGetter<string>) {
  return useQuery(() => ({
    queryKey: ['assets', 'of-service', toValue(serviceId)],
    queryFn: () => getJson(serviceAssetsPath(toValue(serviceId)), z.array(linkedAssetSchema)),
  }))
}

export function useLinkServiceAssets(serviceId: MaybeRefOrGetter<string>) {
  return useInvalidating(
    (assetIds: string[]) =>
      sendJson(
        'PUT',
        serviceAssetsPath(toValue(serviceId)),
        { assetIds },
        z.array(linkedAssetSchema),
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
        : sendJson('PUT', assetPath(id), input, assetSchema),
    'assets',
  )
}

export function useDeleteAsset() {
  return useInvalidating((id: string) => remove(assetPath(id)), 'assets')
}

export function useLinkAssets(key: MaybeRefOrGetter<string>) {
  return useInvalidating(
    (assetIds: string[]) =>
      sendJson('PUT', requestAssetsPath(toValue(key)), { assetIds }, z.array(linkedAssetSchema)),
    'assets',
  )
}

export function useSaveAssetType() {
  return useInvalidating(
    ({ id, input }: { id: string | null; input: AssetTypeInput }) =>
      id === null
        ? sendJson('POST', '/api/asset-types', input, assetTypeSchema)
        : sendJson('PUT', `/api/asset-types/${encodeURIComponent(id)}`, input, assetTypeSchema),
    'asset-types',
  )
}

export function useDeleteAssetType() {
  return useInvalidating(
    (id: string) => remove(`/api/asset-types/${encodeURIComponent(id)}`),
    'asset-types',
  )
}
