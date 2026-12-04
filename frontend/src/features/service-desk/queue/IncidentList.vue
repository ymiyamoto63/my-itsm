<script setup lang="ts">
import { useI18n } from 'vue-i18n'
import { StatusBadge, useIncidents } from '@/features/service-desk/request'
import { cardClass } from '@/shared/ui/classes'
import QueryState from '@/shared/ui/QueryState.vue'

const props = defineProps<{ problemKey: string }>()

const { t } = useI18n()
const incidents = useIncidents(() => props.problemKey)
</script>

<template>
  <section :class="[cardClass, 'space-y-3 p-5']" :aria-label="t('queue.incidents.title')">
    <h2 class="text-sm font-semibold">
      {{ t('queue.incidents.title') }}
      <span v-if="incidents.data.value" class="font-normal text-slate-500">
        ({{ incidents.data.value.length }})
      </span>
    </h2>
    <QueryState :queries="[incidents]">
      <p
        v-if="incidents.data.value?.length === 0"
        class="text-sm text-slate-500 dark:text-slate-400"
      >
        {{ t('queue.incidents.empty') }}
      </p>
      <ul v-else class="divide-y divide-slate-100 dark:divide-slate-800">
        <li
          v-for="incident in incidents.data.value"
          :key="incident.key"
          class="flex items-center justify-between gap-3 py-2"
        >
          <RouterLink :to="`/queue/${incident.key}`" class="min-w-0 text-sm hover:underline">
            <span class="font-mono text-xs text-slate-500">{{ incident.key }}</span>
            <span class="block truncate font-medium">{{ incident.summary }}</span>
          </RouterLink>
          <StatusBadge :status="incident.status" class="shrink-0" />
        </li>
      </ul>
    </QueryState>
  </section>
</template>
