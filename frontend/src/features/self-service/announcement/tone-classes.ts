import type { ServiceCondition, Tone } from './api'

export const toneClass: Record<Tone, string> = {
  INFO: 'border-brand-200 bg-brand-50 text-brand-900 dark:border-brand-500/30 dark:bg-brand-500/10 dark:text-brand-100',
  MAINTENANCE:
    'border-amber-200 bg-amber-50 text-amber-900 dark:border-amber-500/30 dark:bg-amber-500/10 dark:text-amber-100',
  OUTAGE:
    'border-red-200 bg-red-50 text-red-900 dark:border-red-500/30 dark:bg-red-500/10 dark:text-red-100',
}

export const conditionClass: Record<ServiceCondition, string> = {
  OPERATIONAL: 'bg-emerald-100 text-emerald-800 dark:bg-emerald-500/15 dark:text-emerald-200',
  MAINTENANCE: 'bg-amber-100 text-amber-900 dark:bg-amber-500/15 dark:text-amber-100',
  OUTAGE: 'bg-red-100 text-red-800 dark:bg-red-500/15 dark:text-red-100',
}
