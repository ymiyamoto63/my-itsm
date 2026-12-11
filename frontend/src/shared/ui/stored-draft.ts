import { ref, toValue, watch, type MaybeRefOrGetter } from 'vue'
import { z } from 'zod'
import { forgetStored, readStored, writeStored } from './stored'

const draftPrefix = 'draft.'

function storedKey(name: string) {
  return draftPrefix + name
}

export function useStoredDraft(name: MaybeRefOrGetter<string>) {
  const text = ref(readStored(storedKey(toValue(name)), z.string(), ''))
  watch(
    () => toValue(name),
    (next) => {
      text.value = readStored(storedKey(next), z.string(), '')
    },
  )
  watch(text, (value) => {
    if (value.trim() === '') forgetStored(storedKey(toValue(name)))
    else writeStored(storedKey(toValue(name)), value)
  })
  return text
}

export function forgetDrafts() {
  try {
    for (const key of Object.keys(localStorage)) {
      if (key.startsWith(draftPrefix)) localStorage.removeItem(key)
    }
  } catch {
    return
  }
}
