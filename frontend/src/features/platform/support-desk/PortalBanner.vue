<script setup lang="ts">
import type { PortalColor, SupportDesk } from './api'

defineProps<{ supportDesk: Pick<SupportDesk, 'name' | 'description' | 'portal'> }>()

const tone: Record<PortalColor, string> = {
  BLUE: 'bg-blue-50 ring-blue-200 dark:bg-blue-500/10 dark:ring-blue-500/30',
  TEAL: 'bg-teal-50 ring-teal-200 dark:bg-teal-500/10 dark:ring-teal-500/30',
  GREEN: 'bg-green-50 ring-green-200 dark:bg-green-500/10 dark:ring-green-500/30',
  VIOLET: 'bg-violet-50 ring-violet-200 dark:bg-violet-500/10 dark:ring-violet-500/30',
  ROSE: 'bg-rose-50 ring-rose-200 dark:bg-rose-500/10 dark:ring-rose-500/30',
  AMBER: 'bg-amber-50 ring-amber-200 dark:bg-amber-500/10 dark:ring-amber-500/30',
}

const accent: Record<PortalColor, string> = {
  BLUE: 'bg-blue-600',
  TEAL: 'bg-teal-600',
  GREEN: 'bg-green-600',
  VIOLET: 'bg-violet-600',
  ROSE: 'bg-rose-600',
  AMBER: 'bg-amber-500',
}
</script>

<template>
  <header
    :class="['relative overflow-hidden rounded-2xl p-6 ring-1', tone[supportDesk.portal.color]]"
    data-test="portal-banner"
    :data-color="supportDesk.portal.color"
  >
    <span
      :class="['absolute inset-y-0 left-0 w-1.5', accent[supportDesk.portal.color]]"
      aria-hidden="true"
    />
    <h1 class="text-2xl font-bold">{{ supportDesk.name }}</h1>
    <p v-if="supportDesk.description" class="mt-1 text-slate-600 dark:text-slate-300">
      {{ supportDesk.description }}
    </p>
    <p v-if="supportDesk.portal.greeting" class="mt-4 whitespace-pre-wrap text-sm">
      {{ supportDesk.portal.greeting }}
    </p>
  </header>
</template>
