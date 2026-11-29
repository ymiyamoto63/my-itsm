import { describe, expect, it } from 'vitest'
import { LABEL_MAX_LENGTH, MAX_LABELS, typedLabels, withLabels } from '../labels'

describe('labels', () => {
  it('splits what is typed into single words', () => {
    expect(typedLabels(' vpn,network、ＶＰＮ  printer ')).toEqual([
      'vpn',
      'network',
      'VPN',
      'printer',
    ])
    expect(typedLabels('   ')).toEqual([])
  })

  it('adds labels without duplicates, in order', () => {
    expect(withLabels(['vpn'], ['network', 'vpn'])).toEqual(['network', 'vpn'])
  })

  it('refuses labels that are too long or too many', () => {
    expect(withLabels([], ['a'.repeat(LABEL_MAX_LENGTH)])).toEqual(['a'.repeat(LABEL_MAX_LENGTH)])
    expect(withLabels([], ['a'.repeat(LABEL_MAX_LENGTH + 1)])).toBeNull()
    const full = Array.from({ length: MAX_LABELS }, (_, index) => `l${String(index)}`)
    expect(withLabels(full.slice(1), ['l0'])).toHaveLength(MAX_LABELS)
    expect(withLabels(full, ['extra'])).toBeNull()
    expect(withLabels(full, ['l1'])).toHaveLength(MAX_LABELS)
  })
})
