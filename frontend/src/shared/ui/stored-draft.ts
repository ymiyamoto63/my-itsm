import { ref, toValue, watch, type MaybeRefOrGetter } from 'vue'
import { z } from 'zod'
import { forgetStored, readStored, writeStored } from './stored'

export function useStoredDraft(key: MaybeRefOrGetter<string>) {
  const text = ref(readStored(toValue(key), z.string(), ''))
  watch(
    () => toValue(key),
    (next) => {
      text.value = readStored(next, z.string(), '')
    },
  )
  watch(text, (value) => {
    if (value.trim() === '') forgetStored(toValue(key))
    else writeStored(toValue(key), value)
  })
  return text
}
