<script setup lang="ts">
import { computed } from 'vue'

const props = defineProps<{ name: string }>()

const initial = computed(() => props.name.trim().charAt(0).toUpperCase() || '?')
</script>

<template>
  <span
    aria-hidden="true"
    class="inline-flex size-6 shrink-0 items-center justify-center rounded-full bg-primary-soft text-xs font-semibold text-primary-strong"
    >{{ initial }}</span
  >
</template>
