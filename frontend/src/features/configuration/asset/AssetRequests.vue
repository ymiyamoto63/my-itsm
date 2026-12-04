<script setup lang="ts">
import { useI18n } from 'vue-i18n'
import { StatusBadge, WorkCategoryBadge } from '@/features/service-desk/request'
import { cardClass } from '@/shared/ui/classes'
import QueryState from '@/shared/ui/QueryState.vue'
import { useAssetRequests } from './api'

const props = defineProps<{ assetId: string }>()

const { t } = useI18n()
const requests = useAssetRequests(() => props.assetId)
</script>

<template>
  <section :class="[cardClass, 'space-y-3 p-5']" :aria-label="t('asset.requests.title')">
    <h2 class="text-sm font-semibold">
      {{ t('asset.requests.title') }}
      <span v-if="requests.data.value" class="font-normal text-slate-500">
        ({{ requests.data.value.length }})
      </span>
    </h2>
    <QueryState :queries="[requests]">
      <p
        v-if="requests.data.value?.length === 0"
        class="text-sm text-slate-500 dark:text-slate-400"
      >
        {{ t('asset.requests.empty') }}
      </p>
      <ul v-else class="divide-y divide-slate-100 dark:divide-slate-800">
        <li
          v-for="request in requests.data.value"
          :key="request.key"
          class="flex items-center justify-between gap-3 py-2"
        >
          <RouterLink :to="`/queue/${request.key}`" class="min-w-0 text-sm hover:underline">
            <span class="font-mono text-xs text-slate-500">{{ request.key }}</span>
            <span class="block truncate font-medium">{{ request.summary }}</span>
          </RouterLink>
          <div class="flex shrink-0 items-center gap-2">
            <WorkCategoryBadge :category="request.workCategory" />
            <StatusBadge :status="request.status" />
          </div>
        </li>
      </ul>
    </QueryState>
  </section>
</template>
