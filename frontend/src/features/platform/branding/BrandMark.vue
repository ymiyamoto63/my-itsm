<script setup lang="ts">
import { computed } from 'vue'
import { logoUrl, useBranding } from './api'
import { useServiceDeskName } from './service-desk-name'

const branding = useBranding()
const name = useServiceDeskName()
const logo = computed(() =>
  branding.data.value === undefined ? null : logoUrl(branding.data.value),
)
const initial = computed(() => Array.from(name.value)[0] ?? '')
</script>

<template>
  <img
    v-if="logo !== null"
    :src="logo"
    alt=""
    class="size-6 shrink-0 rounded-md object-contain"
    data-testid="service-desk-logo"
  />
  <span
    v-else
    aria-hidden="true"
    class="flex size-6 shrink-0 items-center justify-center rounded-md bg-primary-solid text-xs text-on-accent"
    >{{ initial }}</span
  >
</template>
