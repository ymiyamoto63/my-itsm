import { inject, provide, ref, type InjectionKey } from 'vue'
import { z } from 'zod'
import { readStored, writeStored } from './stored'

interface Folding {
  isOpen: (id: string) => boolean
  toggle: (id: string) => void
}

const foldingKey: InjectionKey<Folding> = Symbol('folding')

export function provideFolding(page: string) {
  const key = `folding.${page}`
  const opened = ref(new Set(readStored(key, z.array(z.string()), [])))
  provide(foldingKey, {
    isOpen: (id) => opened.value.has(id),
    toggle: (id) => {
      const next = new Set(opened.value)
      if (!next.delete(id)) next.add(id)
      opened.value = next
      writeStored(key, [...next])
    },
  })
}

export function useFolding(): Folding | null {
  return inject(foldingKey, null)
}
