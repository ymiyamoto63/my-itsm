<script setup lang="ts">
import type { StatusCategory } from './api'

defineProps<{ status: { name: string; category: StatusCategory } }>()

const tone: Record<StatusCategory, string> = {
  WAITING_FOR_SUPPORT: 'bg-warning-soft text-warning-strong ring-warning/20',
  IN_PROGRESS: 'bg-sky-50 text-sky-800 ring-sky-600/20 dark:bg-sky-500/10 dark:text-sky-200',
  WAITING_FOR_CUSTOMER:
    'bg-violet-50 text-violet-800 ring-violet-600/20 dark:bg-violet-500/10 dark:text-violet-200',
  RESOLVED: 'bg-success-soft text-success-strong ring-success/20',
  CLOSED: 'bg-sunken/10 text-ink-soft ring-line-strong/20',
}
</script>

<template>
  <span
    :class="[
      tone[status.category],
      'inline-flex shrink-0 items-center rounded-full px-2 py-0.5 text-xs font-medium ring-1 ring-inset',
    ]"
  >
    {{ status.name }}
  </span>
</template>
