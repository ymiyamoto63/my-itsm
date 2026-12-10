import { describe, expect, it } from 'vitest'
import { csvTemplate, decodeCsv } from '@/shared/csv/csv'
import { importColumns, readImport } from '../asset-import'

describe('readImport', () => {
  it('maps the columns by their header and keeps other filled columns as attributes', () => {
    const parsed = readImport(
      '組織,名前,種類,型番,設置場所,利用者\n東京, RT-1 ,ルーター,X1,,alice@example.com\n\n大阪,RT-2,ルーター,,本社,',
    )

    expect(parsed.missingColumns).toEqual([])
    expect(parsed.lines).toEqual([2, 4])
    expect(parsed.rows).toEqual([
      {
        type: 'ルーター',
        name: 'RT-1',
        owner: 'alice@example.com',
        company: '',
        organization: '東京',
        attributes: { 型番: 'X1' },
      },
      {
        type: 'ルーター',
        name: 'RT-2',
        owner: '',
        company: '',
        organization: '大阪',
        attributes: { 設置場所: '本社' },
      },
    ])
  })

  it('names the required columns that the header lacks', () => {
    expect(readImport('名前\nRT-1').missingColumns).toEqual(['種類'])
    expect(readImport('').missingColumns).toEqual(['種類', '名前'])
  })

  it('reads its own template as a header without rows', () => {
    const parsed = readImport(decodeCsv(new TextEncoder().encode(csvTemplate(importColumns))))
    expect(parsed.missingColumns).toEqual([])
    expect(parsed.rows).toEqual([])
  })
})
