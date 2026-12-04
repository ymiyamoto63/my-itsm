import { QueryClient } from '@tanstack/vue-query'
import { describe, expect, it, vi } from 'vitest'
import { followRequestUpdates } from '../live-updates'

function follow() {
  const source = new EventTarget()
  const queryClient = new QueryClient()
  const invalidate = vi.spyOn(queryClient, 'invalidateQueries').mockResolvedValue()
  followRequestUpdates(source, queryClient)
  const invalidated = () => invalidate.mock.calls
  return { source, invalidate, invalidated }
}

describe('followRequestUpdates', () => {
  it('refreshes the changed request, my requests, my approvals and the queue', () => {
    const { source, invalidated } = follow()

    source.dispatchEvent(new MessageEvent('request-changed', { data: 'IT-12' }))

    expect(invalidated()).toEqual([
      [{ queryKey: ['requests', 'IT-12'] }],
      [{ queryKey: ['requests', 'mine'] }],
      [{ queryKey: ['requests', 'approvals'] }],
      [{ queryKey: ['queue'] }],
    ])
  })

  it('refreshes everything after reconnecting, since changes may have been missed', () => {
    const { source, invalidate, invalidated } = follow()

    source.dispatchEvent(new Event('open'))
    expect(invalidate).not.toHaveBeenCalled()

    source.dispatchEvent(new Event('open'))
    expect(invalidated()).toEqual([[{ queryKey: ['requests'] }], [{ queryKey: ['queue'] }]])
  })
})
