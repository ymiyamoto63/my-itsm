<script setup lang="ts">
import { useI18n } from 'vue-i18n'
import { useCurrentAnnouncements, type Tone } from './api'

const props = defineProps<{ supportDeskKey: string | null }>()

const { t } = useI18n()
const announcements = useCurrentAnnouncements(() => props.supportDeskKey)

const toneClass: Record<Tone, string> = {
  INFO: 'border-brand-200 bg-brand-50 text-brand-900 dark:border-brand-500/30 dark:bg-brand-500/10 dark:text-brand-100',
  MAINTENANCE:
    'border-amber-200 bg-amber-50 text-amber-900 dark:border-amber-500/30 dark:bg-amber-500/10 dark:text-amber-100',
  OUTAGE:
    'border-red-200 bg-red-50 text-red-900 dark:border-red-500/30 dark:bg-red-500/10 dark:text-red-100',
}
</script>

<template>
  <section
    v-if="announcements.data.value && announcements.data.value.length > 0"
    :aria-label="t('announcement.banner')"
    class="space-y-2"
  >
    <article
      v-for="announcement in announcements.data.value"
      :key="announcement.id"
      :class="['rounded-xl border px-4 py-3', toneClass[announcement.tone]]"
    >
      <h2 class="text-sm font-semibold">
        <span class="mr-2 rounded-full bg-white/70 px-2 py-0.5 text-xs dark:bg-black/20">
          {{ t(`announcement.tones.${announcement.tone}`) }}
        </span>
        {{ announcement.title }}
      </h2>
      <p v-if="announcement.body" class="mt-1 text-sm whitespace-pre-line">
        {{ announcement.body }}
      </p>
    </article>
  </section>
</template>
