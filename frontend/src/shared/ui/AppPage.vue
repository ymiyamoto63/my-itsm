<script setup lang="ts">
import type { RouteLocationRaw } from 'vue-router'
import { pageWidthClass, type PageWidth } from './page'

const {
  title = '',
  lead = '',
  width = 'standard',
  back = null,
} = defineProps<{
  title?: string
  lead?: string
  width?: PageWidth
  back?: { to: RouteLocationRaw; label: string } | null
}>()
</script>

<template>
  <section :class="['mx-auto px-4 py-8 sm:px-6', pageWidthClass[width]]">
    <RouterLink
      v-if="back"
      :to="back.to"
      class="inline-block text-sm text-slate-500 hover:text-slate-700 dark:text-slate-400 dark:hover:text-slate-200"
    >
      ← {{ back.label }}
    </RouterLink>
    <div v-if="title" class="flex flex-wrap items-start justify-between gap-3">
      <div class="min-w-0">
        <h1 class="text-2xl font-bold break-words">{{ title }}</h1>
        <p v-if="lead" class="mt-1 max-w-3xl text-sm text-slate-500 dark:text-slate-400">
          {{ lead }}
        </p>
        <slot name="lead" />
      </div>
      <div v-if="$slots.actions" class="flex shrink-0 flex-wrap items-center gap-2">
        <slot name="actions" />
      </div>
    </div>
    <slot />
  </section>
</template>
