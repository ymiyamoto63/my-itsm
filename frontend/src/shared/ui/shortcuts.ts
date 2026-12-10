import { onBeforeUnmount, onMounted, ref } from 'vue'

export interface Shortcut {
  key: string
  label: string
  run: () => void
}

export const helpKey = '?'

function typingInto(target: EventTarget | null) {
  if (!(target instanceof HTMLElement)) return false
  return (
    target.isContentEditable ||
    target instanceof HTMLInputElement ||
    target instanceof HTMLTextAreaElement ||
    target instanceof HTMLSelectElement
  )
}

export function shortcutFor(event: KeyboardEvent, shortcuts: Shortcut[]) {
  if (event.defaultPrevented || event.isComposing) return undefined
  if (event.ctrlKey || event.metaKey || event.altKey) return undefined
  if (typingInto(event.target)) return undefined
  if (document.querySelector('[role="dialog"]') !== null) return undefined
  return shortcuts.find((shortcut) => shortcut.key === event.key)
}

export function useKeyboardShortcuts(shortcuts: () => Shortcut[]) {
  const helpOpen = ref(false)
  const listen = (event: KeyboardEvent) => {
    const shortcut = shortcutFor(event, [
      ...shortcuts(),
      {
        key: helpKey,
        label: '',
        run: () => {
          helpOpen.value = true
        },
      },
    ])
    if (shortcut === undefined) return
    event.preventDefault()
    shortcut.run()
  }
  onMounted(() => {
    window.addEventListener('keydown', listen)
  })
  onBeforeUnmount(() => {
    window.removeEventListener('keydown', listen)
  })
  return { helpOpen }
}
