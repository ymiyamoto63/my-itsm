<script setup lang="ts">
import type { ItService } from './api'
import ServiceMark from './ServiceMark.vue'
import { serviceColorClass } from './service-look'

defineProps<{ itService: Pick<ItService, 'name' | 'description' | 'portal'> }>()
</script>

<template>
  <header
    :class="[
      'relative overflow-hidden rounded-2xl p-6 ring-1',
      serviceColorClass[itService.portal.color].soft,
      serviceColorClass[itService.portal.color].ring,
    ]"
    data-test="portal-banner"
    :data-color="itService.portal.color"
  >
    <span
      :class="['absolute inset-y-0 left-0 w-1.5', serviceColorClass[itService.portal.color].solid]"
      aria-hidden="true"
    />
    <div class="flex items-start gap-4">
      <ServiceMark :look="itService.portal" size="lg" class="bg-surface!" />
      <div class="min-w-0">
        <h1 class="text-2xl font-bold">{{ itService.name }}</h1>
        <p v-if="itService.description" class="mt-1 text-secondary">
          {{ itService.description }}
        </p>
      </div>
    </div>
    <p v-if="itService.portal.greeting" class="mt-4 whitespace-pre-wrap text-sm">
      {{ itService.portal.greeting }}
    </p>
  </header>
</template>
