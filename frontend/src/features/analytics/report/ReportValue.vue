<script setup lang="ts">
const { value, empty } = defineProps<{ value: string | null; empty: string }>()
</script>

<template>
  <span v-if="value !== null">{{ value }}</span>
  <span v-else
    ><span aria-hidden="true">—</span>
    <span class="ml-2 text-xs font-normal text-muted">{{ empty }}</span></span
  >
</template>
