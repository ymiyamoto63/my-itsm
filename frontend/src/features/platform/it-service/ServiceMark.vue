<script setup lang="ts">
import AppIcon from '@/shared/ui/AppIcon.vue'
import type { ServiceLook } from './api'
import { serviceColorClass, serviceIconName } from './service-look'

withDefaults(defineProps<{ look: ServiceLook; size?: 'sm' | 'md' | 'lg' }>(), { size: 'md' })

const sizeClass = {
  sm: 'size-5 rounded-md [&_svg]:size-3.5',
  md: 'size-8 rounded-lg [&_svg]:size-4.5',
  lg: 'size-11 rounded-xl [&_svg]:size-6',
}
</script>

<template>
  <span
    aria-hidden="true"
    data-test="service-mark"
    :data-color="look.color"
    :data-icon="look.icon"
    :class="[
      'inline-flex shrink-0 items-center justify-center',
      sizeClass[size],
      serviceColorClass[look.color].soft,
      serviceColorClass[look.color].text,
    ]"
  >
    <AppIcon :name="serviceIconName[look.icon]" />
  </span>
</template>
