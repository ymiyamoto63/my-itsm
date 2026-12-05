import { readonly, ref } from 'vue'
import { z } from 'zod'
import { readStored, writeStored } from '@/shared/ui/stored'

const openKey = 'assistant.open'
const open = ref(readStored(openKey, z.boolean(), false))

function setOpen(value: boolean) {
  open.value = value
  writeStored(openKey, value)
}

export function useAssistantPanel() {
  return {
    open: readonly(open),
    setOpen,
    toggle: () => {
      setOpen(!open.value)
    },
  }
}

export function isToggleShortcut(
  event: Pick<KeyboardEvent, 'key' | 'ctrlKey' | 'metaKey' | 'altKey' | 'shiftKey'>,
) {
  return (
    (event.ctrlKey || event.metaKey) &&
    !event.altKey &&
    !event.shiftKey &&
    event.key.toLowerCase() === 'j'
  )
}
