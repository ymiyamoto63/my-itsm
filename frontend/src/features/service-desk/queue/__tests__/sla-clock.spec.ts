import { describe, expect, it } from 'vitest'
import type { SlaClock } from '../api'
import { elapsedShare, hoursAndMinutes, mostUrgent, remainingMinutes, toneOf } from '../sla-clock'

function clock(overrides: Partial<SlaClock>): SlaClock {
  return {
    metric: '解決',
    phase: 'RUNNING',
    goalMinutes: 240,
    elapsedMinutes: 60,
    ...overrides,
  }
}

describe('SLA clocks', () => {
  it('counts the minutes left until the goal', () => {
    expect(remainingMinutes(clock({}))).toBe(180)
    expect(remainingMinutes(clock({ elapsedMinutes: 300 }))).toBe(-60)
  })

  it('shows a clock past its goal as breached, whatever its phase', () => {
    expect(toneOf(clock({}))).toBe('running')
    expect(toneOf(clock({ phase: 'PAUSED' }))).toBe('paused')
    expect(toneOf(clock({ phase: 'STOPPED' }))).toBe('met')
    expect(toneOf(clock({ phase: 'STOPPED', elapsedMinutes: 240 }))).toBe('met')
    expect(toneOf(clock({ phase: 'STOPPED', elapsedMinutes: 241 }))).toBe('breached')
    expect(toneOf(clock({ phase: 'PAUSED', elapsedMinutes: 241 }))).toBe('breached')
  })

  it('warns once a running clock has a quarter of its goal or less left', () => {
    expect(toneOf(clock({ elapsedMinutes: 179 }))).toBe('running')
    expect(toneOf(clock({ elapsedMinutes: 180 }))).toBe('atRisk')
    expect(toneOf(clock({ elapsedMinutes: 240 }))).toBe('atRisk')
    expect(toneOf(clock({ phase: 'PAUSED', elapsedMinutes: 200 }))).toBe('paused')
  })

  it('measures how much of the goal has passed, between none and all of it', () => {
    expect(elapsedShare(clock({}))).toBe(0.25)
    expect(elapsedShare(clock({ elapsedMinutes: 0 }))).toBe(0)
    expect(elapsedShare(clock({ elapsedMinutes: 480 }))).toBe(1)
    expect(elapsedShare(clock({ elapsedMinutes: -5 }))).toBe(0)
    expect(elapsedShare(clock({ goalMinutes: 0, elapsedMinutes: 0 }))).toBe(1)
  })

  it('picks the unstopped clock with the least time left', () => {
    const firstResponse = clock({ metric: '初回応答', goalMinutes: 60, elapsedMinutes: 50 })
    const resolution = clock({ goalMinutes: 960, elapsedMinutes: 50 })

    expect(mostUrgent([resolution, firstResponse])).toBe(firstResponse)
    expect(mostUrgent([firstResponse, resolution])).toBe(firstResponse)
    expect(mostUrgent([{ ...firstResponse, phase: 'STOPPED' }, resolution])).toBe(resolution)
    expect(mostUrgent([{ ...firstResponse, phase: 'STOPPED' }])).toBeUndefined()
    expect(mostUrgent([])).toBeUndefined()
  })

  it('splits minutes into hours and minutes, ignoring the sign', () => {
    expect(hoursAndMinutes(150)).toEqual({ hours: 2, minutes: 30 })
    expect(hoursAndMinutes(-45)).toEqual({ hours: 0, minutes: 45 })
    expect(hoursAndMinutes(120)).toEqual({ hours: 2, minutes: 0 })
  })
})
