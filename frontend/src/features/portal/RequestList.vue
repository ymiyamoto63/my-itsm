<script setup lang="ts">
import { formatDateTime, StatusBadge, type ServiceRequest } from '@/features/request'

defineProps<{ requests: ServiceRequest[] }>()
</script>

<template>
  <ul class="divide-y divide-slate-200 dark:divide-slate-800">
    <li v-for="request in requests" :key="request.key">
      <RouterLink
        :to="{ name: 'request', params: { requestKey: request.key } }"
        class="flex items-center gap-4 px-5 py-3.5 transition hover:bg-slate-50 dark:hover:bg-slate-800/50"
      >
        <span class="w-20 shrink-0 font-mono text-xs text-slate-500">{{ request.key }}</span>
        <span class="min-w-0 flex-1">
          <span class="block truncate font-medium">{{ request.summary }}</span>
          <span class="block truncate text-xs text-slate-500 dark:text-slate-400">
            <template v-if="request.sharedWith">
              {{ request.reporter.displayName }} · {{ request.sharedWith.name }} ·
            </template>
            <template v-else-if="request.participants.length > 0">
              {{ request.reporter.displayName }} ·
            </template>
            {{ request.requestTypeName }} · {{ formatDateTime(request.createdAt) }}
          </span>
        </span>
        <StatusBadge :status="request.status" />
      </RouterLink>
    </li>
  </ul>
</template>
