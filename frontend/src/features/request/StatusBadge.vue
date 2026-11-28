<script setup lang="ts">
import { useI18n } from 'vue-i18n'
import type { RequestStatus } from './api'

defineProps<{ status: RequestStatus }>()

const { t } = useI18n()

const tone: Record<RequestStatus, string> = {
  WAITING_FOR_SUPPORT:
    'bg-amber-50 text-amber-800 ring-amber-600/20 dark:bg-amber-500/10 dark:text-amber-200',
  IN_PROGRESS: 'bg-sky-50 text-sky-800 ring-sky-600/20 dark:bg-sky-500/10 dark:text-sky-200',
  WAITING_FOR_CUSTOMER:
    'bg-violet-50 text-violet-800 ring-violet-600/20 dark:bg-violet-500/10 dark:text-violet-200',
  RESOLVED:
    'bg-emerald-50 text-emerald-800 ring-emerald-600/20 dark:bg-emerald-500/10 dark:text-emerald-200',
  CLOSED: 'bg-slate-100 text-slate-700 ring-slate-500/20 dark:bg-slate-500/10 dark:text-slate-300',
}
</script>

<template>
  <span
    :class="[
      tone[status],
      'inline-flex shrink-0 items-center rounded-full px-2 py-0.5 text-xs font-medium ring-1 ring-inset',
    ]"
  >
    {{ t(`request.status.${status}`) }}
  </span>
</template>
