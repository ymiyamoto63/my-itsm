<script setup lang="ts">
import { useI18n } from 'vue-i18n'
import type { ChangeRisk } from './api'

defineProps<{ risk: ChangeRisk }>()

const { t } = useI18n()

const tone: Record<ChangeRisk, string> = {
  LOW: 'bg-sunken/10 text-ink-soft ring-line-strong/20',
  MEDIUM: 'bg-warning-soft text-warning-strong ring-warning/20',
  HIGH: 'bg-danger-soft text-danger-strong ring-danger/20',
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
