<script setup lang="ts">
import { computed } from 'vue'
import { useI18n } from 'vue-i18n'
import { isOpen } from '@/features/service-desk/request'
import { useMajorIncidents } from './api'

const { t } = useI18n()
const incidents = useMajorIncidents()
const active = computed(() =>
  (incidents.data.value ?? []).filter((incident) => isOpen(incident.status.category)),
)
</script>

<template>
  <section
    v-if="active.length > 0"
    :aria-label="t('majorIncident.banner')"
    class="border-b border-red-200 bg-red-50 text-red-900 dark:border-red-500/30 dark:bg-red-500/10 dark:text-red-100"
  >
    <div class="mx-auto flex max-w-7xl flex-wrap items-center gap-x-4 gap-y-1 px-6 py-2 text-sm">
      <RouterLink :to="{ name: 'major-incidents' }" class="font-semibold hover:underline">
        {{ t('majorIncident.banner') }}
      </RouterLink>
      <RouterLink
        v-for="incident in active"
        :key="incident.key"
        :to="`/queue/${incident.key}`"
        class="min-w-0 break-words hover:underline"
      >
        {{ t('majorIncident.bannerItem', { key: incident.key, summary: incident.summary }) }}
      </RouterLink>
    </div>
  </section>
</template>
