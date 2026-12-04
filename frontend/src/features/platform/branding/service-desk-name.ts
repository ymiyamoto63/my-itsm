import { computed } from 'vue'
import { useI18n } from 'vue-i18n'
import { useBranding } from './api'

export function useServiceDeskName() {
  const { t } = useI18n()
  const branding = useBranding()
  return computed(() => branding.data.value?.name ?? t('app.name'))
}
