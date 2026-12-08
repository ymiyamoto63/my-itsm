import { onBeforeUnmount, onMounted } from 'vue'
import { onBeforeRouteLeave } from 'vue-router'
import { confirmAction, type Confirmation } from './confirm'

export function useLeaveGuard(unsaved: () => boolean, confirmation: Confirmation) {
  onBeforeRouteLeave(() => !unsaved() || confirmAction(confirmation))
  const warn = (event: BeforeUnloadEvent) => {
    if (unsaved()) event.preventDefault()
  }
  onMounted(() => {
    window.addEventListener('beforeunload', warn)
  })
  onBeforeUnmount(() => {
    window.removeEventListener('beforeunload', warn)
  })
}
