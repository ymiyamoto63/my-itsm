<script setup lang="ts">
import { useI18n } from 'vue-i18n'
import type { Priority } from './api'

defineProps<{ priority: Priority }>()

const { t } = useI18n()

const bars: Record<Priority, { filled: number; tone: string }> = {
  HIGHEST: { filled: 4, tone: 'bg-danger-solid' },
  HIGH: { filled: 3, tone: 'bg-warning-solid' },
  MEDIUM: { filled: 2, tone: 'bg-secondary' },
  LOW: { filled: 1, tone: 'bg-faint' },
  LOWEST: { filled: 0, tone: 'bg-faint' },
}

const heights = ['h-1', 'h-1.5', 'h-2', 'h-2.5']
</script>

<template>
  <span class="inline-flex items-center gap-1.5 text-xs font-medium text-secondary">
    <span aria-hidden="true" class="inline-flex items-end gap-px">
      <span
        v-for="(height, index) in heights"
        :key="height"
        :class="[
          height,
          index < bars[priority].filled ? bars[priority].tone : 'bg-sunken-strong',
          'w-[3px] rounded-[1px]',
        ]"
      />
    </span>
    {{ t(`request.priority.${priority}`) }}
  </span>
</template>
