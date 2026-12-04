import type { Period } from './api'

export type ContractState = 'UPCOMING' | 'ACTIVE' | 'ENDED'

export function stateOn(period: Period, today: string): ContractState {
  if (today < period.startsOn) return 'UPCOMING'
  if (period.endsOn !== null && period.endsOn < today) return 'ENDED'
  return 'ACTIVE'
}

export function localToday(now: Date = new Date()): string {
  const month = String(now.getMonth() + 1).padStart(2, '0')
  const day = String(now.getDate()).padStart(2, '0')
  return `${String(now.getFullYear())}-${month}-${day}`
}
