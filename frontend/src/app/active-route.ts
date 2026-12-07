import { computed } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import type { NavGroup } from './navigation'

export function useActiveRoute() {
  const route = useRoute()
  const router = useRouter()
  return (name: string) => {
    if (route.name === name) return true
    const path = router.resolve({ name }).path
    return path !== '/' && route.path.startsWith(`${path}/`)
  }
}

export function useCurrentPlace(groups: () => NavGroup[]) {
  const isActive = useActiveRoute()
  return computed(() => {
    for (const group of groups()) {
      const item = group.items.find((each) => isActive(each.route))
      if (item) return { group: group.label, item: item.label }
    }
    return null
  })
}
