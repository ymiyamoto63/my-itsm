<script setup lang="ts">
import { useI18n } from 'vue-i18n'
import type { WorkCategory } from '@/features/platform/it-service'

defineProps<{ category: WorkCategory }>()

const { t } = useI18n()

const tone: Record<WorkCategory, string> = {
  SERVICE_REQUEST: 'bg-sunken text-ink-soft',
  INCIDENT: 'bg-danger-soft text-danger-strong',
  PROBLEM: 'bg-violet-50 text-violet-700 dark:bg-violet-500/15 dark:text-violet-200',
  CHANGE: 'bg-warning-soft text-warning-strong',
}
</script>

<template>
  <span :class="[tone[category], 'inline-block rounded-full px-2 py-0.5 text-xs font-medium']">
    {{ t(`request.workCategory.${category}`) }}
  </span>
</template>
