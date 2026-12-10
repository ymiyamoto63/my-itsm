import { describe, expect, it } from 'vitest'
import { decodeCsv, importTemplate, parseCsv, readImport } from '../asset-import'

const BOM = String.fromCodePoint(0xfeff)

describe('parseCsv', () => {
  it('reads quoted cells with commas, quotes and line breaks', () => {
    expect(parseCsv('a,"b,c","d ""e"""\r\n"f\ng",h\n')).toEqual([
      { cells: ['a', 'b,c', 'd "e"'], line: 1 },
      { cells: ['f\ng', 'h'], line: 2 },
    ])
  })

  it('skips blank lines but keeps the line numbers of the file', () => {
    expect(parseCsv('a\n\n , \nb')).toEqual([
      { cells: ['a'], line: 1 },
      { cells: ['b'], line: 4 },
    ])
  })

  it('counts the lines inside a quoted cell', () => {
    expect(parseCsv('"x\ny"\nz\r\rw').map((record) => record.line)).toEqual([1, 3, 5])
  })

  it('reads an empty text as no records', () => {
    expect(parseCsv('')).toEqual([])
  })
})

describe('decodeCsv', () => {
  it('drops the byte order mark of UTF-8', () => {
    expect(decodeCsv(new TextEncoder().encode(`${BOM}種類,名前`))).toBe('種類,名前')
  })

  it('reads Shift_JIS when the bytes are not UTF-8', () => {
    expect(decodeCsv(new Uint8Array([0x8e, 0xed, 0x97, 0xde]))).toBe('種類')
  })
})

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
    const parsed = readImport(decodeCsv(new TextEncoder().encode(importTemplate())))
    expect(parsed.missingColumns).toEqual([])
    expect(parsed.rows).toEqual([])
  })
})
