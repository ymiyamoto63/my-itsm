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
  paused:
    'bg-slate-100 text-slate-600 ring-slate-200 dark:bg-slate-800 dark:text-slate-300 dark:ring-slate-700',
  met: 'bg-emerald-50 text-emerald-800 ring-emerald-200 dark:bg-emerald-500/10 dark:text-emerald-200 dark:ring-emerald-500/30',
  breached:
    'bg-red-50 text-red-700 ring-red-200 dark:bg-red-500/10 dark:text-red-200 dark:ring-red-500/30',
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
