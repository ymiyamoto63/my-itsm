<script setup lang="ts">
import { useServiceDeskName } from './service-desk-name'

const name = useServiceDeskName()
</script>

<template>
  <span>{{ name }}</span>
</template>
