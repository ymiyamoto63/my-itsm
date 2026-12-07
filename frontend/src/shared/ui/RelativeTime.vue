<script setup lang="ts">
import { absoluteTime, relativeTime, useNow } from './relative-time'

defineProps<{ at: string }>()

const now = useNow()
</script>

<template>
  <time :datetime="at" :title="absoluteTime(at)">{{ relativeTime(at, now) }}</time>
</template>
