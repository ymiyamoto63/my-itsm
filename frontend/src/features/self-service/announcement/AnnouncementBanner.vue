<script setup lang="ts">
import { useI18n } from 'vue-i18n'
import { useCurrentAnnouncements } from './api'
import { toneClass } from './tone-classes'

const props = defineProps<{ itServiceKey: string | null }>()

const { t } = useI18n()
const announcements = useCurrentAnnouncements(() => props.itServiceKey)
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
