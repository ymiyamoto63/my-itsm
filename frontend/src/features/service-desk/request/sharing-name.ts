import { useI18n } from 'vue-i18n'
import type { CustomerScope } from '@/features/platform/it-service'

export function useSharingName() {
  const { t } = useI18n()
  return (target: Pick<CustomerScope, 'kind' | 'name'>) =>
    target.kind === 'COMPANY' ? t('request.wholeCompany', { name: target.name }) : target.name
}
