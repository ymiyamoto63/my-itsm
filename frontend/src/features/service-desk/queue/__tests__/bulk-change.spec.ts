import { describe, expect, it } from 'vitest'
import { statusChoices } from '../bulk-change'

const request = (...names: string[]) => ({ nextStatuses: names.map((name) => ({ name })) })

describe('bulk status choices', () => {
  it('offers every next status with how many chosen requests can move to it', () => {
    expect(
      statusChoices([
        request('対応中', '解決済み'),
        request('解決済み', 'サポート待ち'),
        request('完了', 'サポート待ち'),
      ]),
    ).toEqual([
      { name: 'サポート待ち', applicable: 2 },
      { name: '解決済み', applicable: 2 },
      { name: '完了', applicable: 1 },
      { name: '対応中', applicable: 1 },
    ])
  })

  it('counts a request once even when two of its statuses share a name', () => {
    expect(statusChoices([request('確認', '確認')])).toEqual([{ name: '確認', applicable: 1 }])
    expect(statusChoices([])).toEqual([])
  })
})
