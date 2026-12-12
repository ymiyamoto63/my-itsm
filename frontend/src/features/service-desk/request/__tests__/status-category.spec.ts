import { describe, expect, it } from 'vitest'
import { isOpen, statusCategories } from '../api'

describe('isOpen', () => {
  it('treats every category but resolved and closed as open, like the backend', () => {
    expect(statusCategories.filter((category) => isOpen(category))).toEqual([
      'WAITING_FOR_SUPPORT',
      'IN_PROGRESS',
      'WAITING_FOR_CUSTOMER',
      'WAITING_FOR_VENDOR',
    ])
  })
})
