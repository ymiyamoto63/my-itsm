import { describe, expect, it } from 'vitest'
import { type CatalogService } from '../api'
import { groupByTier } from '../service-groups'

function service(name: string, tier: CatalogService['tier'], description = ''): CatalogService {
  return { id: crypto.randomUUID(), key: 'SVC', name, description, tier, owners: [] }
}

describe('groupByTier', () => {
  const mail = service('メール', 'TIER_1', 'Exchange Online の送受信')
  const vpn = service('VPN', 'TIER_2', '社外からの接続')
  const wiki = service('社内 Wiki', 'TIER_4')

  it('groups the services by tier and leaves out empty tiers', () => {
    expect(groupByTier([wiki, vpn, mail], '')).toEqual([
      { tier: 'TIER_1', services: [mail] },
      { tier: 'TIER_2', services: [vpn] },
      { tier: 'TIER_4', services: [wiki] },
    ])
  })

  it('keeps the services whose name or description has every typed word, in any width or case', () => {
    expect(groupByTier([wiki, vpn, mail], 'ｅｘｃｈａｎｇｅ 送受信')).toEqual([
      { tier: 'TIER_1', services: [mail] },
    ])
    expect(groupByTier([wiki, vpn, mail], 'vpn 社内')).toEqual([])
  })
})
