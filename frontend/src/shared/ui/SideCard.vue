<script setup lang="ts">
import { computed } from 'vue'
import AppIcon from './AppIcon.vue'
import { cardClass } from './classes'
import { useFolding } from './folding'

const {
  title,
  lead = '',
  summary = '',
  foldId = '',
} = defineProps<{ title: string; lead?: string; summary?: string; foldId?: string }>()

const folding = useFolding()
const foldable = computed(() => folding !== null && foldId !== '')
const open = computed(() => !foldable.value || (folding?.isOpen(foldId) ?? true))
</script>

<template>
  <section :class="[cardClass, foldable ? 'px-4 py-3' : 'p-4']" :aria-label="title">
    <div class="flex items-center justify-between gap-2">
      <h2 class="min-w-0 text-sm font-semibold">
        <button
          v-if="foldable"
          type="button"
          class="-mx-1 flex items-center gap-1 rounded px-1 text-left hover:text-brand-700 dark:hover:text-brand-100"
          :aria-expanded="open"
          @click="folding?.toggle(foldId)"
        >
          <span :class="['transition-transform', open ? 'rotate-90' : '']">
            <AppIcon name="chevron-right" />
          </span>
          {{ title }}
        </button>
        <template v-else>{{ title }}</template>
      </h2>
      <span v-if="!open && summary !== ''" class="shrink-0 text-xs text-muted tabular-nums">
        {{ summary }}
      </span>
      <slot v-if="open" name="actions" />
    </div>
    <div v-if="open" class="mt-3 space-y-3">
      <p v-if="lead !== ''" class="text-xs text-muted">{{ lead }}</p>
      <slot />
    </div>
  </section>
</template>
