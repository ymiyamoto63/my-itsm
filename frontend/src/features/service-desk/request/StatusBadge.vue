<script setup lang="ts">
import type { StatusCategory } from './api'

defineProps<{ status: { name: string; category: StatusCategory } }>()

const tone: Record<StatusCategory, string> = {
  WAITING_FOR_SUPPORT:
    'bg-warning-soft text-warning-strong ring-warning-line before:bg-warning-solid',
  IN_PROGRESS: 'bg-info-soft text-info-strong ring-info-line before:bg-info-solid',
  WAITING_FOR_CUSTOMER: 'bg-sunken text-ink-soft ring-line before:bg-faint',
  WAITING_FOR_VENDOR: 'bg-sunken text-ink-soft ring-line before:bg-info-solid',
  RESOLVED: 'bg-success-soft text-success-strong ring-success-line before:bg-success-solid',
  CLOSED: 'bg-sunken text-muted ring-line before:bg-faint',
}
</script>

<template>
  <span
    :class="[
      tone[status.category],
      'inline-flex shrink-0 items-center gap-1.5 rounded-full py-0.5 pr-2 pl-1.5 text-xs font-semibold whitespace-nowrap ring-1 ring-inset before:size-1.5 before:rounded-full',
    ]"
  >
    {{ status.name }}
  </span>
</template>
