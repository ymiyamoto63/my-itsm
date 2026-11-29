import { onScopeDispose, ref, watch, type Ref } from 'vue'

export function useDebounced(source: Ref<string>, delay = 250) {
  const settled = ref(source.value)
  let timer: ReturnType<typeof setTimeout> | undefined
  watch(source, (value) => {
    clearTimeout(timer)
    timer = setTimeout(() => {
      settled.value = value
    }, delay)
  })
  onScopeDispose(() => {
    clearTimeout(timer)
  })
  return settled
}
