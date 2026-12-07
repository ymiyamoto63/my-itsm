import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest'
import { dismiss, notify, toasts } from '../toast'

beforeEach(() => {
  vi.useFakeTimers()
  toasts.value = []
})

afterEach(() => {
  vi.useRealTimers()
})

describe('notify', () => {
  it('shows the message for a few seconds', () => {
    notify('削除しました')
    expect(toasts.value.map((toast) => toast.message)).toEqual(['削除しました'])

    vi.advanceTimersByTime(4999)
    expect(toasts.value).toHaveLength(1)
    vi.advanceTimersByTime(1)
    expect(toasts.value).toEqual([])
  })

  it('can be closed before it goes away by itself', () => {
    notify('1 つ目')
    notify('2 つ目')
    const first = toasts.value[0]

    if (first !== undefined) dismiss(first.id)

    expect(toasts.value.map((toast) => toast.message)).toEqual(['2 つ目'])
  })
})
