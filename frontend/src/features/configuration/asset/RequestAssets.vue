<script setup lang="ts">
import { useLinkAssets, useRequestAssets } from './api'
import LinkedAssets from './LinkedAssets.vue'

const props = defineProps<{ requestKey: string }>()

const linked = useRequestAssets(() => props.requestKey)
const link = useLinkAssets(() => props.requestKey)
</script>

<template>
  <LinkedAssets
    section="ofRequest"
    :linked="linked.data.value"
    :pending="link.isPending.value"
    :failed="link.error.value !== null"
    @save="(ids, done) => link.mutate(ids, { onSuccess: done })"
  />
</template>
