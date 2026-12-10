import { afterEach, describe, expect, it } from 'vitest'
import { shortcutFor, type Shortcut } from '../shortcuts'

const shortcuts: Shortcut[] = [{ key: 'j', label: '次', run: () => undefined }]

function press(key: string, init: KeyboardEventInit = {}, target: HTMLElement = document.body) {
  const event = new KeyboardEvent('keydown', { key, bubbles: true, cancelable: true, ...init })
  Object.defineProperty(event, 'target', { value: target })
  return event
}

afterEach(() => {
  document.body.innerHTML = ''
})

describe('shortcutFor', () => {
  it('finds the shortcut of a plain key outside fields', () => {
    expect(shortcutFor(press('j'), shortcuts)?.label).toBe('次')
    expect(shortcutFor(press('x'), shortcuts)).toBeUndefined()
  })

  it('leaves keys alone while typing, with modifiers, or with a dialog open', () => {
    for (const field of ['input', 'textarea', 'select']) {
      expect(shortcutFor(press('j', {}, document.createElement(field)), shortcuts)).toBeUndefined()
    }
    expect(shortcutFor(press('j', { ctrlKey: true }), shortcuts)).toBeUndefined()
    expect(shortcutFor(press('j', { metaKey: true }), shortcuts)).toBeUndefined()
    expect(shortcutFor(press('j', { altKey: true }), shortcuts)).toBeUndefined()
    expect(shortcutFor(press('j', { isComposing: true }), shortcuts)).toBeUndefined()
    const handled = press('j')
    handled.preventDefault()
    expect(shortcutFor(handled, shortcuts)).toBeUndefined()

    const dialog = document.createElement('div')
    dialog.setAttribute('role', 'dialog')
    document.body.append(dialog)
    expect(shortcutFor(press('j'), shortcuts)).toBeUndefined()
  })

  it('leaves keys alone in editable text', () => {
    const editor = document.createElement('div')
    editor.contentEditable = 'true'
    Object.defineProperty(editor, 'isContentEditable', { value: true })
    expect(shortcutFor(press('j', {}, editor), shortcuts)).toBeUndefined()
  })
})
