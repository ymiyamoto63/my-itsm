import { describe, expect, it } from 'vitest'
import type { Asset, AssetType } from '../api'
import {
  assetDraftFrom,
  assetInputFrom,
  assetTypeInputFrom,
  attributesFromLines,
  emptyAssetDraft,
} from '../asset-draft'

const laptop: AssetType = {
  id: '00000000-0000-4000-8000-000000000001',
  name: 'ノート PC',
  attributes: ['シリアル番号', 'OS'],
}

const asset: Asset = {
  id: '00000000-0000-4000-8000-000000000002',
  type: { id: laptop.id, name: laptop.name },
  name: 'PC-1',
  owner: {
    id: '00000000-0000-4000-8000-000000000003',
    displayName: 'アリス',
    email: 'alice@example.com',
  },
  customer: { kind: 'ORGANIZATION', id: '00000000-0000-4000-8000-000000000004', name: '本社' },
  attributes: [{ name: 'OS', value: 'Windows' }],
  createdAt: '2030-04-01T00:00:00Z',
  updatedAt: '2030-04-01T00:00:00Z',
}

describe('asset drafts', () => {
  it('starts a new asset with the first type', () => {
    expect(emptyAssetDraft([laptop])).toEqual({
      typeId: laptop.id,
      name: '',
      owner: '',
      customer: null,
      values: {},
    })
    expect(emptyAssetDraft([]).typeId).toBe('')
  })

  it('sends only the filled attributes the type has, and no owner when it is blank', () => {
    const draft = assetDraftFrom(asset)
    expect(draft).toEqual({
      typeId: laptop.id,
      name: 'PC-1',
      owner: 'alice@example.com',
      customer: { kind: 'ORGANIZATION', id: '00000000-0000-4000-8000-000000000004' },
      values: { OS: 'Windows' },
    })
    draft.values = { OS: ' macOS ', シリアル番号: ' ', 色: '黒' }
    draft.owner = ' '
    draft.name = ' PC-2 '

    expect(assetInputFrom(draft, laptop)).toEqual({
      typeId: laptop.id,
      name: 'PC-2',
      owner: null,
      customer: { kind: 'ORGANIZATION', id: '00000000-0000-4000-8000-000000000004' },
      attributes: { OS: 'macOS' },
    })
    expect(assetInputFrom(draft, undefined).attributes).toEqual({})
  })

  it('reads one attribute per line and drops blanks and repeats', () => {
    expect(attributesFromLines(' OS \n\nシリアル番号\nOS')).toEqual(['OS', 'シリアル番号'])
    expect(assetTypeInputFrom(' PC ', 'OS')).toEqual({ name: 'PC', attributes: ['OS'] })
  })
})
