import type { Asset, AssetCustomer, AssetInput, AssetType, AssetTypeInput } from './api'

export interface AssetDraft {
  typeId: string
  name: string
  owner: string
  customer: AssetCustomer | null
  values: Record<string, string>
}

export function emptyAssetDraft(types: AssetType[]): AssetDraft {
  return { typeId: types[0]?.id ?? '', name: '', owner: '', customer: null, values: {} }
}

export function assetDraftFrom(asset: Asset): AssetDraft {
  return {
    typeId: asset.type.id,
    name: asset.name,
    owner: asset.owner?.email ?? '',
    customer: asset.customer === null ? null : { kind: asset.customer.kind, id: asset.customer.id },
    values: Object.fromEntries(
      asset.attributes.map((attribute) => [attribute.name, attribute.value]),
    ),
  }
}

export function assetInputFrom(draft: AssetDraft, type: AssetType | undefined): AssetInput {
  const attributes = type?.attributes ?? []
  return {
    typeId: draft.typeId,
    name: draft.name.trim(),
    owner: draft.owner.trim() === '' ? null : draft.owner.trim(),
    customer: draft.customer,
    attributes: Object.fromEntries(
      attributes.flatMap((attribute) => {
        const value = draft.values[attribute]?.trim() ?? ''
        return value === '' ? [] : [[attribute, value]]
      }),
    ),
  }
}

export function attributesFromLines(lines: string): string[] {
  return [
    ...new Set(
      lines
        .split('\n')
        .map((line) => line.trim())
        .filter((line) => line !== ''),
    ),
  ]
}

export function assetTypeInputFrom(name: string, lines: string): AssetTypeInput {
  return { name: name.trim(), attributes: attributesFromLines(lines) }
}
