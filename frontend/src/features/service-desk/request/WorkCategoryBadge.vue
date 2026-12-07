<script setup lang="ts">
import { useI18n } from 'vue-i18n'
import type { WorkCategory } from '@/features/platform/it-service'

defineProps<{ category: WorkCategory }>()

const { t } = useI18n()

const tone: Record<WorkCategory, string> = {
  SERVICE_REQUEST: 'bg-info-soft text-info-strong',
  INCIDENT: 'bg-danger-soft text-danger-strong',
  PROBLEM: 'bg-investigate-soft text-investigate-strong',
  CHANGE: 'bg-warning-soft text-warning-strong',
}
</script>

<template>
  <span :class="[tone[category], 'inline-block rounded-full px-2 py-0.5 text-xs font-medium']">
    {{ t(`request.workCategory.${category}`) }}
  </span>
</template>
