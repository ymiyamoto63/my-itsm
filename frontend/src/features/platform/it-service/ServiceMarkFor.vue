<script setup lang="ts">
import { computed } from 'vue'
import ServiceMark from './ServiceMark.vue'
import { useServiceLooks } from './service-look'

const props = defineProps<{ itServiceKey: string; size?: 'sm' | 'md' | 'lg' }>()

const lookOf = useServiceLooks()
const look = computed(() => lookOf(props.itServiceKey))
</script>

<template>
  <ServiceMark v-if="look" :look="look" :size="size" />
</template>
