import { useI18n } from 'vue-i18n'
import { hoursAndMinutes } from './sla-clock'

export function useDurationText(): (totalMinutes: number) => string {
  const { t } = useI18n()
  return (totalMinutes) => {
    const { hours, minutes } = hoursAndMinutes(totalMinutes)
    if (hours === 0) return t('queue.sla.minutes', { minutes })
    if (minutes === 0) return t('queue.sla.hours', { hours })
    return t('queue.sla.hoursAndMinutes', { hours, minutes })
  }
}
