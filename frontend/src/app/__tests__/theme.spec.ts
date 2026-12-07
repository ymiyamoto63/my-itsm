import { afterEach, describe, expect, it, vi } from 'vitest'

async function freshTheme() {
  vi.resetModules()
  return import('../theme')
}

describe('theme', () => {
  afterEach(() => {
    localStorage.clear()
    delete document.documentElement.dataset.theme
  })

  it('follows the system until someone chooses a theme', async () => {
    const { applyStoredTheme } = await freshTheme()
    applyStoredTheme()
    expect(document.documentElement.dataset.theme).toBeUndefined()
  })

  it('applies the theme chosen on an earlier visit', async () => {
    localStorage.setItem('theme', JSON.stringify('dark'))
    const { applyStoredTheme } = await freshTheme()
    applyStoredTheme()
    expect(document.documentElement.dataset.theme).toBe('dark')
  })

  it('applies and remembers a chosen theme', async () => {
    const { useTheme } = await freshTheme()
    const { choose, theme } = useTheme()
    choose('dark')
    expect(document.documentElement.dataset.theme).toBe('dark')
    expect(theme.value).toBe('dark')
    expect(JSON.parse(localStorage.getItem('theme') ?? 'null')).toBe('dark')
  })

  it('goes back to the system theme', async () => {
    const { useTheme } = await freshTheme()
    const { choose } = useTheme()
    choose('light')
    choose('system')
    expect(document.documentElement.dataset.theme).toBeUndefined()
  })
})
