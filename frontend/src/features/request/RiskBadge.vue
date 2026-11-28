<script setup lang="ts">
import { useI18n } from 'vue-i18n'
import type { ChangeRisk } from './api'

defineProps<{ risk: ChangeRisk }>()

const { t } = useI18n()

const tone: Record<ChangeRisk, string> = {
  LOW: 'bg-slate-100 text-slate-700 ring-slate-500/20 dark:bg-slate-500/10 dark:text-slate-300',
  MEDIUM: 'bg-amber-50 text-amber-800 ring-amber-600/20 dark:bg-amber-500/10 dark:text-amber-200',
  HIGH: 'bg-red-50 text-red-700 ring-red-600/20 dark:bg-red-500/10 dark:text-red-200',
}
</script>

<template>
  <span
    :class="[
      tone[risk],
      'inline-flex shrink-0 items-center rounded-full px-2 py-0.5 text-xs font-medium ring-1 ring-inset',
    ]"
  >
    {{ t(`request.risk.${risk}`) }}
  </span>
</template>
