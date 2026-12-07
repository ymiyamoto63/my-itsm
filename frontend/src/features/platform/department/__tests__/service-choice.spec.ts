import { describe, expect, it } from 'vitest'
import { preferredService } from '../service-choice'

const services = [
  { key: 'SYS', departmentId: 'system' },
  { key: 'CLD', departmentId: 'cloud' },
  { key: 'NET', departmentId: 'network' },
]
const none = () => 0

describe('preferredService', () => {
  it('opens the service chosen last time while it still exists', () => {
    expect(preferredService(services, 'NET', new Set(['cloud']), none)).toBe('NET')
    expect(preferredService(services, 'GONE', new Set(['cloud']), none)).toBe('CLD')
  })

  it('prefers a service of one of my departments that has something to show', () => {
    const counts = new Map([['NET', 3]])
    const countOf = (key: string) => counts.get(key) ?? 0

    expect(preferredService(services, '', new Set(['cloud', 'network']), countOf)).toBe('NET')
    expect(preferredService(services, '', new Set(['cloud']), countOf)).toBe('CLD')
    expect(preferredService(services, '', new Set(), countOf)).toBe('NET')
  })

  it('falls back to the first service, or nothing when there is none', () => {
    expect(preferredService(services, '', new Set(), none)).toBe('SYS')
    expect(preferredService([], '', new Set(), none)).toBe('')
  })
})
