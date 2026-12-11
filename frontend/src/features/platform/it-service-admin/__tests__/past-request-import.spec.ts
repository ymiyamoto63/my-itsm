import { describe, expect, it } from 'vitest'
import {
  distinctValues,
  guessPriority,
  guessRequestType,
  readPastRequestImport,
  toImportRows,
} from '../past-request-import'

const labels = { HIGHEST: '最高', HIGH: '高', MEDIUM: '中', LOW: '低', LOWEST: '最低' } as const

describe('past request import', () => {
  it('reads the columns by name and needs the original key, summary and created date', () => {
    const parsed = readPastRequestImport(
      '件名,元の番号,作成日時,優先度,リクエストタイプ\n繋がらない,OLD-1,2024/04/01, 高 ,障害\n',
    )

    expect(parsed.missingColumns).toEqual([])
    expect(parsed.rows[0]).toMatchObject({
      originalKey: 'OLD-1',
      summary: '繋がらない',
      createdAt: '2024/04/01',
      priority: '高',
      requestType: '障害',
      log: '',
    })
    expect(readPastRequestImport('件名\nあ\n').missingColumns).toEqual(['元の番号', '作成日時'])
  })

  it('lists each mapped value once', () => {
    const rows = readPastRequestImport(
      '元の番号,件名,作成日時,優先度\n1,a,2024/04/01,高\n2,b,2024/04/01,\n3,c,2024/04/01,高\n4,d,2024/04/01,低\n',
    ).rows

    expect(distinctValues(rows, 'priority')).toEqual(['高', '低'])
    expect(distinctValues(rows, 'requestType')).toEqual([])
  })

  it('guesses request types by name and priorities by label or code, else medium', () => {
    const types = [{ id: 'type-1', name: 'ネットワーク障害' }]

    expect(guessRequestType('ﾈｯﾄﾜｰｸ障害', types)).toBe('type-1')
    expect(guessRequestType('相談', types)).toBeNull()
    expect(guessPriority('最高', labels)).toBe('HIGHEST')
    expect(guessPriority('low', labels)).toBe('LOW')
    expect(guessPriority('緊急', labels)).toBe('MEDIUM')
  })

  it('applies the chosen mapping to every row', () => {
    const rows = readPastRequestImport(
      '元の番号,件名,作成日時,優先度,リクエストタイプ\n1,a,2024/04/01,高,障害\n2,b,2024/04/01,,\n',
    ).rows

    expect(toImportRows(rows, { 障害: 'type-1' }, { 高: 'HIGH' })).toEqual([
      expect.objectContaining({ originalKey: '1', requestTypeId: 'type-1', priority: 'HIGH' }),
      expect.objectContaining({ originalKey: '2', requestTypeId: null, priority: 'MEDIUM' }),
    ])
  })
})
