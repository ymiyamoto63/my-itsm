<script setup lang="ts">
import { computed, ref } from 'vue'
import { useI18n } from 'vue-i18n'
import {
  AnnouncementForm,
  formatPeriod,
  type AnnouncementBody,
} from '@/features/self-service/announcement'
import { useItServices } from '@/features/platform/it-service'
import type { ServiceRequest } from '@/features/service-desk/request'
import { secondaryButtonClass } from '@/shared/ui/classes'
import { useAnnounceRequest, useRequestAnnouncements } from './api'

const props = defineProps<{ request: ServiceRequest }>()

const { t } = useI18n()
const itServices = useItServices()
const manages = computed(
  () =>
    itServices.data.value?.find((itService) => itService.key === props.request.itServiceKey)
      ?.manageable === true,
)
const announcements = useRequestAnnouncements(() => props.request.key)
const announce = useAnnounceRequest(() => props.request.key)
const writing = ref(false)

const initial = computed<AnnouncementBody>(() => ({
  itServiceKey: props.request.itServiceKey,
  customers: [],
  title: props.request.summary,
  body: '',
  tone: props.request.workCategory === 'CHANGE' ? 'MAINTENANCE' : 'OUTAGE',
  startsAt: new Date().toISOString(),
  endsAt: null,
}))

function save(body: AnnouncementBody) {
  announce.mutate(
    { ...body, itServiceKey: props.request.itServiceKey },
    { onSuccess: () => (writing.value = false) },
  )
}
import SideCard from '@/shared/ui/SideCard.vue'
</script>

<template>
  <SideCard
    :title="t('requestAnnouncement.title')"
    :lead="t('requestAnnouncement.lead')"
    fold-id="announcements"
    :summary="t('common.count', { count: announcements.data.value?.length ?? 0 })"
  >
    <ul v-if="announcements.data.value?.length" class="space-y-2 text-sm">
      <li v-for="announcement in announcements.data.value" :key="announcement.id">
        <p class="font-medium">
          <span class="mr-1 text-xs text-muted">
            {{ t(`announcement.tones.${announcement.tone}`) }}
          </span>
          {{ announcement.title }}
        </p>
        <p class="text-xs text-muted">
          {{ formatPeriod(announcement.startsAt, announcement.endsAt) }}
          <template v-if="announcement.notifiedAt">
            · {{ t('requestAnnouncement.mailed') }}
          </template>
        </p>
      </li>
    </ul>
    <p v-else-if="announcements.data.value" class="text-sm text-muted">
      {{ t('requestAnnouncement.none') }}
    </p>
    <template v-if="manages">
      <AnnouncementForm
        v-if="writing"
        :initial="initial"
        :saving="announce.isPending.value"
        :failed="announce.isError.value"
        @save="save"
        @cancel="writing = false"
      />
      <div v-else class="flex flex-wrap gap-2">
        <button
          type="button"
          :class="secondaryButtonClass"
          @click="
            () => {
              announce.reset()
              writing = true
            }
          "
        >
          {{ t('requestAnnouncement.write') }}
        </button>
        <RouterLink
          v-if="announcements.data.value?.length"
          :to="{ name: 'admin-announcements' }"
          class="self-center text-sm font-medium text-primary-strong hover:underline"
        >
          {{ t('requestAnnouncement.manage') }}
        </RouterLink>
      </div>
    </template>
  </SideCard>
</template>
