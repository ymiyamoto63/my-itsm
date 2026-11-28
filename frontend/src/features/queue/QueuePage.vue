<script setup lang="ts">
import { computed } from 'vue'
import { useI18n } from 'vue-i18n'
import { useRoute } from 'vue-router'
import { formatDateTime, PriorityLabel, StatusBadge } from '@/features/request'
import { cardClass, emptyStateClass } from '@/shared/ui/classes'
import QueryState from '@/shared/ui/QueryState.vue'
import { queueViews, useQueue, useSla } from './api'
import SlaBadge from './SlaBadge.vue'
import { mostUrgent } from './sla-clock'
import { queueViewOf } from './queue-view'

const { t } = useI18n()
const route = useRoute()
const view = computed(() => queueViewOf(route.query.view))
const queue = useQueue(view)
const sla = useSla(() => queue.data.value?.map((request) => request.key) ?? [])

function urgentClocks(key: string) {
  const urgent = mostUrgent(sla.data.value?.get(key) ?? [])
  return urgent === undefined ? [] : [urgent]
}
</script>

<template>
  <section class="mx-auto max-w-7xl px-6 py-10">
    <h1 class="text-2xl font-bold">{{ t('queue.title') }}</h1>
    <p class="mt-1 text-sm text-slate-500 dark:text-slate-400">{{ t('queue.lead') }}</p>

    <nav
      :aria-label="t('queue.title')"
      class="mt-6 flex gap-1 overflow-x-auto border-b border-slate-200 dark:border-slate-800"
    >
      <RouterLink
        v-for="candidate in queueViews"
        :key="candidate"
        :to="{ name: 'queue', query: { view: candidate.toLowerCase() } }"
        :aria-current="candidate === view ? 'page' : undefined"
        :class="[
          '-mb-px border-b-2 px-3 py-2 text-sm whitespace-nowrap transition',
          candidate === view
            ? 'border-brand-600 font-semibold text-brand-700 dark:text-brand-100'
            : 'border-transparent text-slate-500 hover:text-slate-800 dark:hover:text-slate-200',
        ]"
      >
        {{ t(`queue.views.${candidate}`) }}
      </RouterLink>
    </nav>

    <QueryState :queries="[queue]">
      <p v-if="queue.data.value?.length === 0" :class="emptyStateClass">
        {{ t(`queue.empty.${view}`) }}
      </p>
      <div v-else :class="[cardClass, 'mt-6 overflow-x-auto']">
        <table class="w-full text-left text-sm">
          <thead class="text-xs text-slate-500 dark:text-slate-400">
            <tr class="border-b border-slate-200 dark:border-slate-800">
              <th scope="col" class="px-4 py-2.5 font-medium">{{ t('queue.columns.key') }}</th>
              <th scope="col" class="px-4 py-2.5 font-medium">{{ t('queue.columns.summary') }}</th>
              <th scope="col" class="px-4 py-2.5 font-medium">{{ t('queue.columns.reporter') }}</th>
              <th scope="col" class="px-4 py-2.5 font-medium">{{ t('queue.columns.priority') }}</th>
              <th scope="col" class="px-4 py-2.5 font-medium">{{ t('queue.columns.assignee') }}</th>
              <th scope="col" class="px-4 py-2.5 font-medium">{{ t('queue.columns.status') }}</th>
              <th scope="col" class="px-4 py-2.5 font-medium">{{ t('queue.columns.sla') }}</th>
              <th scope="col" class="px-4 py-2.5 font-medium">
                {{ t('queue.columns.updatedAt') }}
              </th>
            </tr>
          </thead>
          <tbody class="divide-y divide-slate-200 dark:divide-slate-800">
            <tr
              v-for="request in queue.data.value"
              :key="request.key"
              class="transition hover:bg-slate-50 dark:hover:bg-slate-800/50"
            >
              <td class="px-4 py-3 font-mono text-xs whitespace-nowrap text-slate-500">
                {{ request.key }}
              </td>
              <td class="max-w-md px-4 py-3">
                <RouterLink
                  :to="{ name: 'queue-request', params: { requestKey: request.key } }"
                  class="block truncate font-medium hover:text-brand-700 hover:underline dark:hover:text-brand-100"
                >
                  {{ request.summary }}
                </RouterLink>
                <span class="block truncate text-xs text-slate-500 dark:text-slate-400">
                  {{ request.requestTypeName }}
                </span>
              </td>
              <td class="px-4 py-3 whitespace-nowrap">{{ request.reporter.displayName }}</td>
              <td class="px-4 py-3 whitespace-nowrap">
                <PriorityLabel :priority="request.priority" />
              </td>
              <td class="px-4 py-3 whitespace-nowrap">
                <span v-if="request.assignee">{{ request.assignee.displayName }}</span>
                <span v-else class="text-slate-400">{{ t('queue.unassigned') }}</span>
              </td>
              <td class="px-4 py-3"><StatusBadge :status="request.status" /></td>
              <td class="px-4 py-3">
                <SlaBadge
                  v-for="clock in urgentClocks(request.key)"
                  :key="clock.metric"
                  :clock="clock"
                />
              </td>
              <td class="px-4 py-3 text-xs whitespace-nowrap text-slate-500">
                {{ formatDateTime(request.updatedAt) }}
              </td>
            </tr>
          </tbody>
        </table>
      </div>
    </QueryState>
  </section>
</template>
