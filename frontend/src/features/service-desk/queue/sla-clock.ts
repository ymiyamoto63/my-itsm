import type { ClockTiming, SlaClock } from './api'

export type SlaTone = 'running' | 'atRisk' | 'paused' | 'met' | 'breached'

const atRiskShare = 0.25

export function remainingMinutes(clock: ClockTiming): number {
  return clock.goalMinutes - clock.elapsedMinutes
}

export function toneOf(clock: ClockTiming): SlaTone {
  if (remainingMinutes(clock) < 0) return 'breached'
  if (clock.phase === 'STOPPED') return 'met'
  if (clock.phase !== 'RUNNING') return 'paused'
  return remainingMinutes(clock) <= clock.goalMinutes * atRiskShare ? 'atRisk' : 'running'
}

export function elapsedShare(clock: ClockTiming): number {
  if (clock.goalMinutes <= 0) return 1
  return Math.min(Math.max(clock.elapsedMinutes / clock.goalMinutes, 0), 1)
}

export function mostUrgent(clocks: readonly SlaClock[]): SlaClock | undefined {
  return clocks
    .filter((clock) => clock.phase !== 'STOPPED')
    .reduce<SlaClock | undefined>(
      (urgent, clock) =>
        urgent === undefined || remainingMinutes(clock) < remainingMinutes(urgent) ? clock : urgent,
      undefined,
    )
}

export function hoursAndMinutes(totalMinutes: number): { hours: number; minutes: number } {
  const absolute = Math.abs(totalMinutes)
  return { hours: Math.floor(absolute / 60), minutes: absolute % 60 }
}
