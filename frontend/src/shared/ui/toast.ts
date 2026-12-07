import { ref } from 'vue'

export interface Toast {
  id: number
  message: string
}

const TOAST_MILLISECONDS = 5000

export const toasts = ref<Toast[]>([])
let nextId = 0

export function dismiss(id: number) {
  toasts.value = toasts.value.filter((toast) => toast.id !== id)
}

export function notify(message: string) {
  const id = nextId++
  toasts.value = [...toasts.value, { id, message }]
  setTimeout(() => {
    dismiss(id)
  }, TOAST_MILLISECONDS)
}
