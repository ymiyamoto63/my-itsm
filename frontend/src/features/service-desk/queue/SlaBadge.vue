<script setup lang="ts">
import { computed } from 'vue'
import { useI18n } from 'vue-i18n'
import type { ClockTiming } from './api'
import { useDurationText } from './duration-text'
import { remainingMinutes, toneOf } from './sla-clock'

const props = defineProps<{ clock: ClockTiming }>()

const { t } = useI18n()

const toneClass = {
  running:
    'bg-sky-50 text-sky-800 ring-sky-200 dark:bg-sky-500/10 dark:text-sky-200 dark:ring-sky-500/30',
  paused: 'bg-sunken text-secondary ring-line',
  met: 'bg-success-soft text-success-strong ring-success-line',
  breached: 'bg-danger-soft text-danger-strong ring-danger-line',
}

const tone = computed(() => toneOf(props.clock))

const durationText = useDurationText()
const duration = computed(() => durationText(remainingMinutes(props.clock)))
</script>

<template>
  <span
    data-test="sla-badge"
    :class="[
      toneClass[tone],
      'inline-flex items-center rounded-md px-1.5 py-0.5 text-xs font-medium whitespace-nowrap ring-1 ring-inset',
    ]"
  >
    {{ t(`queue.sla.tone.${tone}`, { duration }) }}
  </span>
</template>
