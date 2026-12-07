import { ref } from 'vue'
import { z } from 'zod'
import { readStored, writeStored } from '@/shared/ui/stored'

export const themeChoices = ['system', 'light', 'dark'] as const
export type ThemeChoice = (typeof themeChoices)[number]

const storageKey = 'theme'
const theme = ref<ThemeChoice>(readStored(storageKey, z.enum(themeChoices), 'system'))

function apply(choice: ThemeChoice) {
  const root = document.documentElement
  if (choice === 'system') delete root.dataset.theme
  else root.dataset.theme = choice
}

export function applyStoredTheme() {
  apply(theme.value)
}

export function useTheme() {
  function choose(choice: ThemeChoice) {
    theme.value = choice
    writeStored(storageKey, choice)
    apply(choice)
  }
  return { theme, choose }
}
