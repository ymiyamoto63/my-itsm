<script setup lang="ts">
import { computed, ref } from 'vue'
import { useI18n } from 'vue-i18n'
import { z } from 'zod'
import { PopoverContent, PopoverPortal, PopoverRoot, PopoverTrigger } from 'reka-ui'
import AppIcon from '@/shared/ui/AppIcon.vue'
import { cardClass } from '@/shared/ui/classes'
import { useServiceStatus } from './api'
import { readStored, writeStored } from '@/shared/ui/stored'

const { t } = useI18n()
const status = useServiceStatus()
const seenKey = 'announcements.seen'
const seen = ref(readStored(seenKey, z.array(z.string()), []))
const current = computed(() => {
  const page = status.data.value
  if (!page) return []
  return [
    ...page.general.map((announcement) => ({ ...announcement, itServiceName: null })),
    ...page.services.flatMap((service) =>
      service.current.map((announcement) => ({
        ...announcement,
        itServiceName: service.itServiceName,
      })),
    ),
  ]
})
const unseen = computed(() => current.value.filter((each) => !seen.value.includes(each.id)).length)

function markSeen(open: boolean) {
  if (!open) return
  seen.value = current.value.map((each) => each.id)
  writeStored(seenKey, seen.value)
}
</script>

<template>
  <PopoverRoot @update:open="markSeen">
    <PopoverTrigger
      :aria-label="
        unseen > 0 ? t('announcement.bellUnseen', { count: unseen }) : t('announcement.bell')
      "
      class="relative flex size-9 items-center leading-9 justify-center rounded-full text-slate-600 transition hover:bg-slate-100 dark:text-slate-300 dark:hover:bg-slate-800"
    >
      <AppIcon name="bell" />
      <span
        v-if="unseen > 0"
        aria-hidden="true"
        class="absolute top-0.5 right-0.5 min-w-4 rounded-full bg-red-600 px-1 text-center text-[10px] leading-4 font-semibold text-white"
        >{{ unseen }}</span
      >
    </PopoverTrigger>
    <PopoverPortal>
      <PopoverContent
        align="end"
        :side-offset="6"
        :class="[cardClass, 'z-30 max-h-96 w-80 max-w-[calc(100vw-2rem)] overflow-y-auto p-3']"
      >
        <p class="text-sm font-semibold">{{ t('announcement.bell') }}</p>
        <p v-if="current.length === 0" class="mt-2 text-sm text-slate-500 dark:text-slate-400">
          {{ t('announcement.none') }}
        </p>
        <ul v-else class="mt-2 space-y-3">
          <li v-for="announcement in current" :key="announcement.id" class="text-sm">
            <p class="text-xs text-slate-500 dark:text-slate-400">
              {{ t(`announcement.tones.${announcement.tone}`) }}
              <template v-if="announcement.itServiceName">
                · {{ announcement.itServiceName }}
              </template>
            </p>
            <p class="font-medium">{{ announcement.title }}</p>
            <p
              v-if="announcement.body"
              class="mt-0.5 whitespace-pre-line text-slate-600 dark:text-slate-300"
            >
              {{ announcement.body }}
            </p>
          </li>
        </ul>
        <RouterLink
          :to="{ name: 'service-status' }"
          class="mt-3 block text-sm font-medium text-brand-700 hover:underline dark:text-brand-300"
        >
          {{ t('announcement.status.seeAll') }}
        </RouterLink>
      </PopoverContent>
    </PopoverPortal>
  </PopoverRoot>
</template>
