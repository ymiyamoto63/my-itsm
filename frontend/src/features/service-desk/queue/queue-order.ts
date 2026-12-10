import { ref } from 'vue'

const lastQueue = ref<string[]>([])

export function rememberQueue(keys: string[]) {
  lastQueue.value = keys
}

export function neighborIn(keys: string[], key: string, step: number) {
  const index = keys.indexOf(key)
  if (index === -1) return null
  return keys[index + step] ?? null
}

export function neighborInLastQueue(key: string, step: number) {
  return neighborIn(lastQueue.value, key, step)
}
