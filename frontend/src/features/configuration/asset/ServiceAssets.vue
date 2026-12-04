<script setup lang="ts">
import { SERVICE_ASSET_LIMIT, useLinkServiceAssets, useServiceAssets } from './api'
import LinkedAssets from './LinkedAssets.vue'

const props = defineProps<{ serviceId: string }>()

const linked = useServiceAssets(() => props.serviceId)
const link = useLinkServiceAssets(() => props.serviceId)
</script>

<template>
  <LinkedAssets
    section="ofService"
    :linked="linked.data.value"
    :pending="link.isPending.value"
    :failed="link.error.value !== null"
    :limit="SERVICE_ASSET_LIMIT"
    @save="(ids, done) => link.mutate(ids, { onSuccess: done })"
  />
</template>
