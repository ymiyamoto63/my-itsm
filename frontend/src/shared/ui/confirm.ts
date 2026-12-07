import { shallowRef } from 'vue'

export interface Confirmation {
  message: string
  action: string
  destructive?: boolean
}

interface PendingConfirmation extends Confirmation {
  answer: (confirmed: boolean) => void
}

export const pendingConfirmation = shallowRef<PendingConfirmation | null>(null)

export function confirmAction(confirmation: Confirmation): Promise<boolean> {
  pendingConfirmation.value?.answer(false)
  return new Promise((resolve) => {
    pendingConfirmation.value = {
      ...confirmation,
      answer: (confirmed) => {
        pendingConfirmation.value = null
        resolve(confirmed)
      },
    }
  })
}
