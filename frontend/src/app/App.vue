<script setup lang="ts">
import { onMounted, ref } from 'vue'

const status = ref('checking...')

onMounted(async () => {
  try {
    const res = await fetch('/actuator/health')
    const body: { status: string } = await res.json()
    status.value = body.status
  } catch {
    status.value = 'UNREACHABLE'
  }
})
</script>

<template>
  <h1>my-jsm</h1>
  <p>
    Backend: <output>{{ status }}</output>
  </p>
</template>
