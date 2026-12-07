import type { ServiceCondition, Tone } from './api'

export const toneClass: Record<Tone, string> = {
  INFO: 'border-brand-200 bg-brand-50 text-brand-900 dark:border-brand-500/30 dark:bg-brand-500/10 dark:text-brand-100',
  MAINTENANCE: 'border-warning-line bg-warning-soft text-warning-strong',
  OUTAGE: 'border-danger-line bg-danger-soft text-danger-strong',
}

export const conditionClass: Record<ServiceCondition, string> = {
  OPERATIONAL: 'bg-success-soft text-success-strong',
  MAINTENANCE: 'bg-warning-soft text-warning-strong',
  OUTAGE: 'bg-danger-soft text-danger-strong',
}
