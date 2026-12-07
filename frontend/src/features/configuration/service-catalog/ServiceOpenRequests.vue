<script setup lang="ts">
import { useI18n } from 'vue-i18n'
import { StatusBadge, WorkCategoryBadge } from '@/features/service-desk/request'
import QueryState from '@/shared/ui/QueryState.vue'
import { useOpenRequests } from './api'

const props = defineProps<{ serviceId: string }>()

const { t } = useI18n()
const requests = useOpenRequests(() => props.serviceId)
</script>

<template>
  <QueryState :queries="[requests]">
    <ul class="divide-y divide-line">
      <li
        v-for="request in requests.data.value"
        :key="request.key"
        class="flex flex-wrap items-center justify-between gap-x-3 gap-y-1 py-2"
      >
        <RouterLink :to="`/queue/${request.key}`" class="min-w-0 text-sm hover:underline">
          <span class="font-mono text-xs text-muted">{{ request.key }}</span>
          <span class="block font-medium break-words">{{ request.summary }}</span>
        </RouterLink>
        <div class="flex shrink-0 items-center gap-2">
          <span class="text-xs text-muted">
            {{ request.assignee ?? t('serviceCatalog.unassigned') }}
          </span>
          <WorkCategoryBadge :category="request.workCategory" />
          <StatusBadge :status="request.status" />
        </div>
      </li>
    </ul>
  </QueryState>
</template>
