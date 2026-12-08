import { computed, onBeforeUnmount, ref, watchEffect } from 'vue'

const heading = ref<{ owner: symbol; text: string } | null>(null)

export function announcePageHeading(text: () => string) {
  const owner = Symbol('page')
  watchEffect(() => {
    heading.value = { owner, text: text() }
  })
  onBeforeUnmount(() => {
    if (heading.value?.owner === owner) heading.value = null
  })
}

export function useDocumentTitle(fallback: () => string, siteName: () => string) {
  const title = computed(() => {
    const announced = heading.value?.text ?? ''
    const page = announced === '' ? fallback() : announced
    return [page, siteName()].filter((part) => part !== '').join(' - ')
  })
  watchEffect(() => {
    document.title = title.value
  })
  return title
}
