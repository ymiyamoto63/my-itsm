import { watchEffect } from 'vue'
import { useBranding } from './api'

export function useBrandColorOnPage() {
  const branding = useBranding()
  watchEffect(() => {
    const color = branding.data.value?.color
    const root = document.documentElement
    if (color === undefined || color === 'INDIGO') delete root.dataset.brand
    else root.dataset.brand = color
  })
}
