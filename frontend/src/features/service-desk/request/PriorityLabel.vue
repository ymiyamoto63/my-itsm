<script setup lang="ts">
import { useI18n } from 'vue-i18n'
import type { Priority } from './api'

defineProps<{ priority: Priority }>()

const { t } = useI18n()

const tone: Record<Priority, string> = {
  HIGHEST: 'text-red-600 dark:text-red-400',
  HIGH: 'text-orange-600 dark:text-orange-400',
  MEDIUM: 'text-slate-600 dark:text-slate-300',
  LOW: 'text-sky-600 dark:text-sky-400',
  LOWEST: 'text-slate-400',
}

const mark: Record<Priority, string> = {
  HIGHEST: '⇈',
  HIGH: '↑',
  MEDIUM: '＝',
  LOW: '↓',
  LOWEST: '⇊',
}
</script>

<template>
  <span :class="[tone[priority], 'inline-flex items-center gap-1 text-xs font-medium']">
    <span aria-hidden="true">{{ mark[priority] }}</span>
    {{ t(`request.priority.${priority}`) }}
  </span>
</template>
