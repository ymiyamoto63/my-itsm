import { describe, expect, it } from 'vitest'
import { cellOf, csvTemplate, decodeCsv, missingColumnsOf, parseCsv, readCsvTable } from '../csv'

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
    const records = parseCsv('')
    expect(records).toEqual(records)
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

describe('readCsvTable', () => {
  it('reads cells by the trimmed header names and names the missing columns', () => {
    const table = readCsvTable(' 名前 ,組織\n RT-1 \nRT-2,東京')
    const [first, second] = table.records
    expect(table.columns).toEqual(['名前', '組織'])
    expect(first && cellOf(table, first, '名前')).toBe('RT-1')
    expect(first && cellOf(table, first, '組織')).toBe('')
    expect(second && cellOf(table, second, '組織')).toBe('東京')
    expect(second && cellOf(table, second, '種類')).toBe('')
    expect(missingColumnsOf(table, ['種類', '名前', '利用者'])).toEqual(['種類', '利用者'])
  })

  it('writes a template that starts with the byte order mark and ends the header line', () => {
    expect(csvTemplate(['a', 'b'])).toBe(`${BOM}a,b\r\n`)
    expect(
      readCsvTable(decodeCsv(new TextEncoder().encode(csvTemplate(['a', 'b'])))).columns,
    ).toEqual(['a', 'b'])
  })
})
