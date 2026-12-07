<script setup lang="ts">
import { useI18n } from 'vue-i18n'
import { StatusBadge, useSharingName, type ServiceRequest } from '@/features/service-desk/request'
import { ServiceMarkFor } from '@/features/platform/it-service'
import AppIcon from '@/shared/ui/AppIcon.vue'
import RelativeTime from '@/shared/ui/RelativeTime.vue'

defineProps<{ requests: ServiceRequest[]; viewerId?: string }>()

const { t } = useI18n()
const sharingName = useSharingName()
</script>

<template>
  <ul class="divide-y divide-line">
    <li v-for="request in requests" :key="request.key">
      <RouterLink
        :to="{ name: 'request', params: { requestKey: request.key } }"
        class="flex items-center gap-4 px-5 py-3.5 transition hover:bg-sunken/50"
      >
        <span class="hidden w-28 shrink-0 items-center gap-2 font-mono text-xs text-muted sm:flex">
          <ServiceMarkFor :it-service-key="request.itServiceKey" size="sm" />
          {{ request.key }}
        </span>
        <span class="min-w-0 flex-1">
          <span class="block truncate font-medium">{{ request.summary }}</span>
          <span class="mt-0.5 flex flex-wrap items-center gap-x-1.5 gap-y-1 text-xs text-muted">
            <span class="font-mono sm:hidden">{{ request.key }} ·</span>
            <span>
              {{
                request.reporter.id === viewerId ? t('portal.you') : request.reporter.displayName
              }}
              · {{ request.requestTypeName }} · <RelativeTime :at="request.createdAt" />
            </span>
            <span
              v-if="request.sharedWith"
              class="inline-flex items-center gap-1 rounded-full bg-info-soft px-2 py-0.5 text-info-strong [&_svg]:size-3.5"
            >
              <AppIcon name="building" />
              {{ t('portal.sharedBadge', { name: sharingName(request.sharedWith) }) }}
            </span>
            <span
              v-else-if="request.reporter.id === viewerId"
              class="inline-flex items-center gap-1 rounded-full bg-sunken px-2 py-0.5 text-secondary [&_svg]:size-3.5"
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
