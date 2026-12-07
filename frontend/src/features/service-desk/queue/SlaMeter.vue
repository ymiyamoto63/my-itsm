<script setup lang="ts">
import { computed } from 'vue'
import type { ClockTiming } from './api'
import { elapsedShare, toneOf, type SlaTone } from './sla-clock'

const props = defineProps<{ clock: ClockTiming }>()

const fill: Record<SlaTone, string> = {
  running: 'bg-info-solid',
  atRisk: 'bg-warning-solid',
  paused: 'bg-faint',
  met: 'bg-success-solid',
  breached: 'bg-danger-solid',
}

const width = computed(() => `${String(Math.round(elapsedShare(props.clock) * 100))}%`)
</script>

<template>
  <span aria-hidden="true" class="block h-1.5 overflow-hidden rounded-full bg-sunken">
    <span
      data-test="sla-meter"
      :class="[fill[toneOf(clock)], 'block h-full rounded-full']"
      :style="{ width }"
    />
  </span>
</template>
