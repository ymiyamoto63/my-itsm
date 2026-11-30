import { tiers, type ItService, type Tier } from './api'

export interface TierGroup {
  tier: Tier
  services: ItService[]
}

function normalized(text: string) {
  return text.normalize('NFKC').toLowerCase()
}

function matches(query: string, service: ItService) {
  const text = normalized(`${service.name}\n${service.description}`)
  return normalized(query)
    .split(/\s+/)
    .filter((term) => term !== '')
    .every((term) => text.includes(term))
}

export function groupByTier(services: ItService[], query: string): TierGroup[] {
  const shown = services.filter((service) => matches(query, service))
  return tiers
    .map((tier) => ({ tier, services: shown.filter((service) => service.tier === tier) }))
    .filter((group) => group.services.length > 0)
}
