import { computed } from 'vue'
import { useI18n } from 'vue-i18n'
import { useCustomerScopes, type CustomerScope } from '@/features/platform/it-service'

export function useCustomerNames() {
  const { t } = useI18n()
  const scopes = useCustomerScopes()
  const choices = computed(() => {
    let company = ''
    return (scopes.data.value ?? []).map((scope: CustomerScope) => {
      if (scope.kind === 'COMPANY') company = scope.name
      return {
        kind: scope.kind,
        id: scope.id,
        label:
          scope.kind === 'COMPANY'
            ? t('announcement.wholeCompany', { name: scope.name })
            : `${company} / ${scope.name}`,
      }
    })
  })
  function nameOf(id: string): string {
    return choices.value.find((choice) => choice.id === id)?.label ?? ''
  }
  return { choices, nameOf }
}
