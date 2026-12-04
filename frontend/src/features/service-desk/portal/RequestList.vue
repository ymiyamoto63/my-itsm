<script setup lang="ts">
import { useI18n } from 'vue-i18n'
import {
  formatDateTime,
  StatusBadge,
  useSharingName,
  type ServiceRequest,
} from '@/features/service-desk/request'
import AppIcon from '@/shared/ui/AppIcon.vue'

defineProps<{ requests: ServiceRequest[]; viewerId?: string }>()

const { t } = useI18n()
const sharingName = useSharingName()
</script>

<template>
  <ul class="divide-y divide-slate-200 dark:divide-slate-800">
    <li v-for="request in requests" :key="request.key">
      <RouterLink
        :to="{ name: 'request', params: { requestKey: request.key } }"
        class="flex items-center gap-4 px-5 py-3.5 transition hover:bg-slate-50 dark:hover:bg-slate-800/50"
      >
        <span class="hidden w-20 shrink-0 font-mono text-xs text-slate-500 sm:block">
          {{ request.key }}
        </span>
        <span class="min-w-0 flex-1">
          <span class="block truncate font-medium">{{ request.summary }}</span>
          <span
            class="mt-0.5 flex flex-wrap items-center gap-x-1.5 gap-y-1 text-xs text-slate-500 dark:text-slate-400"
          >
            <span class="font-mono sm:hidden">{{ request.key }} ·</span>
            <span>
              {{
                request.reporter.id === viewerId ? t('portal.you') : request.reporter.displayName
              }}
              · {{ request.requestTypeName }} · {{ formatDateTime(request.createdAt) }}
            </span>
            <span
              v-if="request.sharedWith"
              class="inline-flex items-center gap-1 rounded-full bg-sky-50 px-2 py-0.5 text-sky-800 dark:bg-sky-500/15 dark:text-sky-100 [&_svg]:size-3.5"
            >
              <AppIcon name="building" />
              {{ t('portal.sharedBadge', { name: sharingName(request.sharedWith) }) }}
            </span>
            <span
              v-else-if="request.reporter.id === viewerId"
              class="inline-flex items-center gap-1 rounded-full bg-slate-100 px-2 py-0.5 text-slate-600 dark:bg-slate-800 dark:text-slate-300 [&_svg]:size-3.5"
            >
              <AppIcon name="lock" />
              {{ t('portal.privateBadge') }}
            </span>
          </span>
        </span>
        <StatusBadge :status="request.status" />
      </RouterLink>
    </li>
  </ul>
</template>
