<script setup lang="ts">
import { useI18n } from 'vue-i18n'
import type { WorkCategory } from '@/features/platform/support-desk'

defineProps<{ category: WorkCategory }>()

const { t } = useI18n()

const tone: Record<WorkCategory, string> = {
  SERVICE_REQUEST: 'bg-slate-100 text-slate-700 dark:bg-slate-800 dark:text-slate-200',
  INCIDENT: 'bg-red-50 text-red-700 dark:bg-red-500/15 dark:text-red-200',
  PROBLEM: 'bg-violet-50 text-violet-700 dark:bg-violet-500/15 dark:text-violet-200',
  CHANGE: 'bg-amber-50 text-amber-800 dark:bg-amber-500/15 dark:text-amber-100',
}
</script>

<template>
  <span :class="[tone[category], 'inline-block rounded-full px-2 py-0.5 text-xs font-medium']">
    {{ t(`request.workCategory.${category}`) }}
  </span>
</template>
