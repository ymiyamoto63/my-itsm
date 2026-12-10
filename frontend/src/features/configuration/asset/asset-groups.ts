import type { customerScopeKinds } from '@/features/platform/it-service'

interface Held {
  customer: { kind: (typeof customerScopeKinds)[number]; id: string; name: string } | null
}

export interface HolderLabels {
  none: string
  wholeCompany: (name: string) => string
}

export function groupByHolder<T extends Held>(assets: T[], labels: HolderLabels) {
  const byHolder = new Map<string, { key: string; label: string; assets: T[] }>()
  for (const asset of assets) {
    const key = asset.customer === null ? '' : `${asset.customer.kind}:${asset.customer.id}`
    const label =
      asset.customer === null
        ? labels.none
        : asset.customer.kind === 'COMPANY'
          ? labels.wholeCompany(asset.customer.name)
          : asset.customer.name
    const group = byHolder.get(key) ?? { key, label, assets: [] }
    group.assets.push(asset)
    byHolder.set(key, group)
  }
  return [...byHolder.values()].sort(
    (left, right) =>
      Number(left.key === '') - Number(right.key === '') || left.label.localeCompare(right.label),
  )
}
