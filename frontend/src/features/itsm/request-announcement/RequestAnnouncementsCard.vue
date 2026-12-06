<script setup lang="ts">
import { computed, ref } from 'vue'
import { useI18n } from 'vue-i18n'
import {
  AnnouncementForm,
  formatPeriod,
  type AnnouncementBody,
} from '@/features/self-service/announcement'
import type { ServiceRequest } from '@/features/service-desk/request'
import { cardClass, secondaryButtonClass } from '@/shared/ui/classes'
import { useAnnounceRequest, useRequestAnnouncements } from './api'

const props = defineProps<{ request: ServiceRequest; admin: boolean }>()

const { t } = useI18n()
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
</script>

<template>
  <section :class="[cardClass, 'space-y-3 p-5']" :aria-label="t('requestAnnouncement.title')">
    <div>
      <h2 class="text-sm font-semibold">{{ t('requestAnnouncement.title') }}</h2>
      <p class="mt-1 text-xs text-slate-500 dark:text-slate-400">
        {{ t('requestAnnouncement.lead') }}
      </p>
    </div>
    <ul v-if="announcements.data.value?.length" class="space-y-2 text-sm">
      <li v-for="announcement in announcements.data.value" :key="announcement.id">
        <p class="font-medium">
          <span class="mr-1 text-xs text-slate-500 dark:text-slate-400">
            {{ t(`announcement.tones.${announcement.tone}`) }}
          </span>
          {{ announcement.title }}
        </p>
        <p class="text-xs text-slate-500 dark:text-slate-400">
          {{ formatPeriod(announcement.startsAt, announcement.endsAt) }}
          <template v-if="announcement.notifiedAt">
            · {{ t('requestAnnouncement.mailed') }}
          </template>
        </p>
      </li>
    </ul>
    <p v-else-if="announcements.data.value" class="text-sm text-slate-500 dark:text-slate-400">
      {{ t('requestAnnouncement.none') }}
    </p>
    <template v-if="admin">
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
          class="self-center text-sm font-medium text-brand-700 hover:underline dark:text-brand-300"
        >
          {{ t('requestAnnouncement.manage') }}
        </RouterLink>
      </div>
    </template>
  </section>
</template>
