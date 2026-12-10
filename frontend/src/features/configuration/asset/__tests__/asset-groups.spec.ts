import { describe, expect, it } from 'vitest'
import { groupByHolder } from '../asset-groups'

const labels = { none: '顧客なし', wholeCompany: (name: string) => `${name} (企業全体)` }

function asset(name: string, customer: { kind: 'COMPANY' | 'ORGANIZATION'; name: string } | null) {
  return { name, customer: customer && { ...customer, id: customer.name } }
}

describe('groupByHolder', () => {
  it('puts same-named assets under their own customers, and assets without one last', () => {
    const groups = groupByHolder(
      [
        asset('VM-HOST-01', null),
        asset('FW-01', { kind: 'ORGANIZATION', name: 'サンプル工業' }),
        asset('FW-01', { kind: 'ORGANIZATION', name: 'サンプル商事' }),
        asset('ウイルス対策ソフト', { kind: 'COMPANY', name: 'サンプル商事' }),
        asset('FW-02', { kind: 'ORGANIZATION', name: 'サンプル工業' }),
      ],
      labels,
    )

    expect(groups.map((group) => [group.label, group.assets.map((item) => item.name)])).toEqual([
      ['サンプル工業', ['FW-01', 'FW-02']],
      ['サンプル商事', ['FW-01']],
      ['サンプル商事 (企業全体)', ['ウイルス対策ソフト']],
      ['顧客なし', ['VM-HOST-01']],
    ])
  })
})
