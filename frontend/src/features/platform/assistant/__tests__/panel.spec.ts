import { describe, expect, it } from 'vitest'
import { isToggleShortcut, useAssistantPanel } from '../panel'

const key = (init: Partial<KeyboardEvent>) => ({
  key: 'j',
  ctrlKey: false,
  metaKey: false,
  altKey: false,
  shiftKey: false,
  ...init,
})

describe('isToggleShortcut', () => {
  it('takes Ctrl+J and Command+J', () => {
    expect(isToggleShortcut(key({ ctrlKey: true }))).toBe(true)
    expect(isToggleShortcut(key({ metaKey: true, key: 'J' }))).toBe(true)
  })

  it('ignores J alone, with other modifiers, and other keys', () => {
    expect(isToggleShortcut(key({}))).toBe(false)
    expect(isToggleShortcut(key({ ctrlKey: true, shiftKey: true }))).toBe(false)
    expect(isToggleShortcut(key({ ctrlKey: true, altKey: true }))).toBe(false)
    expect(isToggleShortcut(key({ ctrlKey: true, key: 'k' }))).toBe(false)
  })
})

describe('useAssistantPanel', () => {
  it('remembers whether the panel is open', () => {
    const { open, toggle } = useAssistantPanel()

    toggle()
    expect(open.value).toBe(true)
    expect(localStorage.getItem('assistant.open')).toBe('true')
    toggle()
    expect(open.value).toBe(false)
    expect(localStorage.getItem('assistant.open')).toBe('false')
  })
})
