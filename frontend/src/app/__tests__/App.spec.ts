import { afterEach, describe, expect, it, vi } from 'vitest'
import { flushPromises, mount } from '@vue/test-utils'
import App from '../App.vue'

afterEach(() => vi.unstubAllGlobals())

describe('App', () => {
  it('shows the backend health status', async () => {
    vi.stubGlobal('fetch', vi.fn().mockResolvedValue(Response.json({ status: 'UP' })))
    const wrapper = mount(App)
    await flushPromises()
    expect(wrapper.get('output').text()).toBe('UP')
  })

  it('shows UNREACHABLE when the request fails', async () => {
    vi.stubGlobal('fetch', vi.fn().mockRejectedValue(new TypeError('network')))
    const wrapper = mount(App)
    await flushPromises()
    expect(wrapper.get('output').text()).toBe('UNREACHABLE')
  })
})
