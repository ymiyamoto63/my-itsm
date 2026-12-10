<script setup lang="ts">
import { computed } from 'vue'
import { useI18n } from 'vue-i18n'
import type { RouteLocationRaw } from 'vue-router'
import { useOpenAlertTotal } from '@/features/alerting/alert'
import { useMajorIncidents } from '@/features/itsm/major-incident'
import {
  QUEUE_LIMIT,
  SlaBadge,
  mostUrgent,
  remainingMinutes,
  useQueueView,
  useSla,
} from '@/features/service-desk/queue'
import {
  PriorityLabel,
  StatusBadge,
  isOpen,
  useApprovals,
  useReplyApprovals,
} from '@/features/service-desk/request'
import { useTaskList } from '@/features/service-desk/task'
import AppPage from '@/shared/ui/AppPage.vue'
import EmptyState from '@/shared/ui/EmptyState.vue'
import { cardClass, secondaryButtonClass } from '@/shared/ui/classes'
import { urgentFirst } from './urgency'

const SHOWN = 10

const { t } = useI18n()
const assigned = useQueueView('MINE')
const unassigned = useQueueView('UNASSIGNED')
const tasks = useTaskList('MINE')
const approvals = useApprovals()
const replyApprovals = useReplyApprovals()
const openAlerts = useOpenAlertTotal()
const majorIncidents = useMajorIncidents()

const sla = useSla(() => assigned.data.value?.map((request) => request.key) ?? [])
const urgentClock = (key: string) => mostUrgent(sla.data.value?.get(key) ?? [])
const urgentClocks = (key: string) => {
  const clock = urgentClock(key)
  return clock === undefined ? [] : [clock]
}
const ordered = computed(() =>
  urgentFirst(assigned.data.value ?? [], (key) => {
    const clock = urgentClock(key)
    return clock === undefined ? undefined : remainingMinutes(clock)
  }).slice(0, SHOWN),
)

interface Tile {
  id: string
  count: number | undefined
  capped: boolean
  to: RouteLocationRaw
}

const tiles = computed((): Tile[] => [
  {
    id: 'assigned',
    count: assigned.data.value?.length,
    capped: assigned.data.value?.length === QUEUE_LIMIT,
    to: { name: 'queue', query: { view: 'mine' } },
  },
  {
    id: 'unassigned',
    count: unassigned.data.value?.length,
    capped: unassigned.data.value?.length === QUEUE_LIMIT,
    to: { name: 'queue', query: { view: 'unassigned' } },
  },
  { id: 'tasks', count: tasks.data.value?.length, capped: false, to: { name: 'tasks' } },
  {
    id: 'approvals',
    count:
      approvals.data.value === undefined || replyApprovals.data.value === undefined
        ? undefined
        : approvals.data.value.length + replyApprovals.data.value.length,
    capped: false,
    to: { name: 'approvals' },
  },
  { id: 'alerts', count: openAlerts.value, capped: false, to: { name: 'alerts' } },
  {
    id: 'majorIncidents',
    count: majorIncidents.data.value?.filter((incident) => isOpen(incident.status.category)).length,
    capped: false,
    to: { name: 'major-incidents' },
  },
])
</script>

<template>
  <AppPage width="wide" :title="t('myWork.title')" :lead="t('myWork.lead')">
    <section class="mt-6" :aria-label="t('myWork.counts')">
      <ul class="grid grid-cols-2 gap-3 sm:grid-cols-3 2xl:grid-cols-6">
        <li v-for="tile in tiles" :key="tile.id">
          <RouterLink
            :to="tile.to"
            :class="[
              cardClass,
              'block h-full p-4 transition hover:border-primary-line hover:shadow-md',
            ]"
          >
            <span class="block text-xs font-medium text-muted">
              {{ t(`myWork.tiles.${tile.id}`) }}
            </span>
            <span
              :class="[
                'mt-1 block text-2xl font-bold tabular-nums',
                tile.count ? 'text-ink' : 'text-faint',
              ]"
            >
              {{
                tile.count === undefined
                  ? '…'
                  : tile.capped
                    ? t('myWork.atLeast', { count: tile.count })
                    : tile.count
              }}
            </span>
          </RouterLink>
        </li>
      </ul>
    </section>

    <section class="mt-8" aria-labelledby="my-work-assigned">
      <div class="flex flex-wrap items-baseline justify-between gap-2">
        <h2 id="my-work-assigned" class="text-lg font-semibold">
          {{ t('myWork.assignedTitle') }}
        </h2>
        <RouterLink
          :to="{ name: 'queue', query: { view: 'mine' } }"
          class="text-sm text-primary hover:underline"
        >
          {{ t('myWork.seeAll') }}
        </RouterLink>
      </div>
      <EmptyState
        v-if="assigned.data.value?.length === 0"
        class="mt-3"
        :message="t('myWork.assignedEmpty')"
      >
        <RouterLink
          :to="{ name: 'queue', query: { view: 'unassigned' } }"
          :class="secondaryButtonClass"
        >
          {{ t('myWork.seeUnassigned') }}
        </RouterLink>
      </EmptyState>
      <ul v-else-if="ordered.length > 0" :class="[cardClass, 'mt-3 divide-y divide-line']">
        <li v-for="request in ordered" :key="request.key">
          <RouterLink
            :to="{ name: 'queue-request', params: { requestKey: request.key } }"
            class="flex flex-wrap items-center gap-x-3 gap-y-1 px-4 py-3 hover:bg-sunken"
          >
            <span class="font-mono text-xs text-muted">{{ request.key }}</span>
            <span class="min-w-0 flex-1 truncate font-medium">{{ request.summary }}</span>
            <PriorityLabel :priority="request.priority" />
            <StatusBadge :status="request.status" />
            <SlaBadge
              v-for="clock in urgentClocks(request.key)"
              :key="clock.metric"
              :clock="clock"
            />
          </RouterLink>
        </li>
      </ul>
    </section>
  </AppPage>
</template>
