<script setup lang="ts">
import { useI18n } from 'vue-i18n'
import { cardClass } from '@/shared/ui/classes'
import { useRequestAssets } from './api'

const props = defineProps<{ requestKey: string }>()
const { t } = useI18n()
const linked = useRequestAssets(() => props.requestKey)
</script>

<template>
  <section
    v-if="linked.data.value?.length"
    :aria-label="t('asset.mine.ofRequest')"
    :class="[cardClass, 'p-5']"
  >
    <h2 class="text-sm font-semibold">{{ t('asset.mine.ofRequest') }}</h2>
    <ul class="mt-2 space-y-1 text-sm">
      <li v-for="asset in linked.data.value" :key="asset.id">
        {{ asset.name }}
        <span class="text-xs text-slate-500 dark:text-slate-400">{{ asset.typeName }}</span>
      </li>
    </ul>
  </section>
</template>
