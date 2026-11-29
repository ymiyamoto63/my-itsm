import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest'
import { effectScope, nextTick, ref } from 'vue'
import { useDebounced } from '../debounced'

describe('useDebounced', () => {
  beforeEach(() => {
    vi.useFakeTimers()
  })
  afterEach(() => {
    vi.useRealTimers()
  })

  it('settles on the last value once typing pauses', async () => {
    const scope = effectScope()
    const typed = ref('v')
    const settled = scope.run(() => useDebounced(typed, 250))
    typed.value = 'vp'
    await nextTick()
    vi.advanceTimersByTime(200)
    typed.value = 'vpn'
    await nextTick()
    vi.advanceTimersByTime(200)
    expect(settled?.value).toBe('v')
    vi.advanceTimersByTime(50)
    expect(settled?.value).toBe('vpn')
    scope.stop()
  })

  it('drops a pending value when its scope ends', async () => {
    const scope = effectScope()
    const typed = ref('')
    const settled = scope.run(() => useDebounced(typed))
    typed.value = 'vpn'
    await nextTick()
    scope.stop()
    vi.advanceTimersByTime(1000)
    expect(settled?.value).toBe('')
  })
})
