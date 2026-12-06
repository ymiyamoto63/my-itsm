<script setup lang="ts">
import { computed, ref } from 'vue'
import { useI18n } from 'vue-i18n'
import { useRoute, useRouter, type LocationQueryRaw } from 'vue-router'
import {
  formatDateTime,
  PriorityLabel,
  StatusBadge,
  WorkCategoryBadge,
} from '@/features/service-desk/request'
import {
  cardClass,
  emptyStateClass,
  quietButtonClass,
  secondaryButtonClass,
} from '@/shared/ui/classes'
import QueryState from '@/shared/ui/QueryState.vue'
import {
  QUEUE_LIMIT,
  useDeleteFilter,
  useQueue,
  useSaveFilter,
  useSavedFilters,
  useSla,
  type SavedFilter,
} from './api'
import BulkBar from './BulkBar.vue'
import QueueFilterBar from './QueueFilterBar.vue'
import SaveFilterDialog from './SaveFilterDialog.vue'
import SlaBadge from './SlaBadge.vue'
import { mostUrgent } from './sla-clock'
import {
  CUSTOM_VIEW,
  filterFromQuery,
  filterToQuery,
  presetFilter,
  queueViews,
  sameFilter,
  toSearchParams,
  type QueueFilter,
  type QueueView,
} from './queue-filter'

const { t } = useI18n()
const route = useRoute()
const router = useRouter()
const savedFilters = useSavedFilters()
const saveFilter = useSaveFilter()
const deleteFilter = useDeleteFilter()

const savedId = computed(() => (typeof route.query.saved === 'string' ? route.query.saved : null))
const base = computed(() => savedFilters.data.value?.find((saved) => saved.id === savedId.value))
const isCustom = computed(() => route.query.view === CUSTOM_VIEW)
const preset = computed<QueueView>(
  () => queueViews.find((view) => view.toLowerCase() === route.query.view) ?? 'MINE',
)

const filter = computed<QueueFilter | null>(() => {
  if (isCustom.value) return filterFromQuery(route.query)
  if (savedId.value === null) return presetFilter(preset.value)
  return base.value?.filter ?? null
})
const editable = computed({
  get: () => filter.value ?? presetFilter(preset.value),
  set: (next: QueueFilter) => {
    const query: LocationQueryRaw = { view: CUSTOM_VIEW, ...filterToQuery(next) }
    if (savedId.value !== null) query.saved = savedId.value
    void router.replace({ query })
  },
})
const changedFromBase = computed(
  () =>
    base.value !== undefined &&
    filter.value !== null &&
    !sameFilter(filter.value, base.value.filter),
)

const queue = useQueue(filter)
const exportHref = computed(() => {
  if (filter.value === null) return null
  const zone = new URLSearchParams({ zone: Intl.DateTimeFormat().resolvedOptions().timeZone })
  const params = toSearchParams(filter.value)
  return `/api/queue/export?${params === '' ? '' : `${params}&`}${zone.toString()}`
})
const sla = useSla(() => queue.data.value?.map((request) => request.key) ?? [])

const chosen = ref<Set<string>>(new Set())
const selected = computed(() =>
  (queue.data.value ?? []).filter((request) => chosen.value.has(request.key)),
)
const allSelected = computed(
  () => (queue.data.value?.length ?? 0) > 0 && selected.value.length === queue.data.value?.length,
)

function toggle(key: string) {
  const next = new Set(chosen.value)
  if (!next.delete(key)) next.add(key)
  chosen.value = next
}

function toggleAll() {
  chosen.value = allSelected.value
    ? new Set()
    : new Set(queue.data.value?.map((request) => request.key))
}

function urgentClocks(key: string) {
  const urgent = mostUrgent(sla.data.value?.get(key) ?? [])
  return urgent === undefined ? [] : [urgent]
}

function isActivePreset(view: QueueView) {
  return !isCustom.value && savedId.value === null && preset.value === view
}

function openSaved(saved: SavedFilter) {
  void router.push({ query: { saved: saved.id } })
}

function saveChanges() {
  const current = base.value
  if (current === undefined || filter.value === null) return
  saveFilter.mutate(
    { id: current.id, input: { name: current.name, shared: current.shared, filter: filter.value } },
    { onSuccess: openSaved },
  )
}

function removeSaved() {
  const current = base.value
  if (current === undefined) return
  deleteFilter.mutate(current.id, { onSuccess: () => void router.push({ query: {} }) })
}

const emptyMessage = computed(() =>
  !isCustom.value && savedId.value === null
    ? t(`queue.empty.${preset.value}`)
    : t('queue.empty.FILTERED'),
)
</script>

<template>
  <section class="mx-auto max-w-7xl px-6 py-10">
    <div class="flex flex-wrap items-center justify-between gap-3">
      <h1 class="text-2xl font-bold">{{ t('queue.title') }}</h1>
      <RouterLink :to="{ name: 'raise-on-behalf' }" :class="secondaryButtonClass">
        {{ t('onBehalf.open') }}
      </RouterLink>
    </div>
    <p class="mt-1 text-sm text-slate-500 dark:text-slate-400">{{ t('queue.lead') }}</p>

    <div class="mt-6 grid gap-6 lg:grid-cols-[14rem_minmax(0,1fr)]">
      <nav :aria-label="t('queue.views.title')" class="space-y-4 text-sm">
        <ul class="space-y-1">
          <li v-for="view in queueViews" :key="view">
            <RouterLink
              :to="{ name: 'queue', query: { view: view.toLowerCase() } }"
              :aria-current="isActivePreset(view) ? 'page' : undefined"
              :class="[
                'block rounded-lg px-3 py-2 transition',
                isActivePreset(view)
                  ? 'bg-white font-semibold text-brand-700 shadow-xs ring-1 ring-slate-200 dark:bg-slate-900 dark:text-brand-100 dark:ring-slate-800'
                  : 'text-slate-600 hover:bg-white dark:text-slate-300 dark:hover:bg-slate-900',
              ]"
            >
              {{ t(`queue.views.${view}`) }}
            </RouterLink>
          </li>
        </ul>
        <div>
          <h2 class="px-3 text-xs font-semibold text-slate-500 dark:text-slate-400">
            {{ t('queue.saved.title') }}
          </h2>
          <p
            v-if="savedFilters.data.value?.length === 0"
            class="mt-1 px-3 text-xs text-slate-500 dark:text-slate-400"
          >
            {{ t('queue.saved.none') }}
          </p>
          <ul class="mt-1 space-y-1">
            <li v-for="saved in savedFilters.data.value" :key="saved.id">
              <RouterLink
                data-test="saved-filter"
                :to="{ name: 'queue', query: { saved: saved.id } }"
                :aria-current="savedId === saved.id ? 'page' : undefined"
                :class="[
                  'block rounded-lg px-3 py-2 transition',
                  savedId === saved.id
                    ? 'bg-white font-semibold text-brand-700 shadow-xs ring-1 ring-slate-200 dark:bg-slate-900 dark:text-brand-100 dark:ring-slate-800'
                    : 'text-slate-600 hover:bg-white dark:text-slate-300 dark:hover:bg-slate-900',
                ]"
              >
                {{ saved.name }}
                <span v-if="!saved.mine" class="block text-xs font-normal text-slate-500">
                  {{ t('queue.saved.sharedBy', { name: saved.owner.displayName }) }}
                </span>
                <span v-else-if="saved.shared" class="block text-xs font-normal text-slate-500">
                  {{ t('queue.saved.sharedByMe') }}
                </span>
              </RouterLink>
            </li>
          </ul>
        </div>
      </nav>

      <div class="min-w-0">
        <QueueFilterBar v-model="editable" />
        <div class="mt-3 flex flex-wrap items-center gap-2">
          <SaveFilterDialog
            v-if="filter !== null && (base === undefined || changedFromBase)"
            :filter="filter"
            @saved="openSaved"
          />
          <button
            v-if="base?.mine && changedFromBase"
            type="button"
            :class="secondaryButtonClass"
            :disabled="saveFilter.isPending.value"
            @click="saveChanges"
          >
            {{ t('queue.saved.saveChanges', { name: base.name }) }}
          </button>
          <button
            v-if="base?.mine && !changedFromBase"
            type="button"
            :class="quietButtonClass"
            :disabled="deleteFilter.isPending.value"
            @click="removeSaved"
          >
            {{ t('queue.saved.delete') }}
          </button>
          <a v-if="exportHref !== null" :href="exportHref" download :class="quietButtonClass">
            {{ t('queue.exportCsv') }}
          </a>
          <p
            v-if="saveFilter.isError.value"
            role="alert"
            class="w-full text-sm text-red-600 dark:text-red-400"
          >
            {{ t('common.saveFailed') }}
          </p>
          <p
            v-if="deleteFilter.isError.value"
            role="alert"
            class="w-full text-sm text-red-600 dark:text-red-400"
          >
            {{ t('common.deleteFailed') }}
          </p>
        </div>

        <BulkBar :selected="selected" @clear="chosen = new Set()" />

        <QueryState :queries="[savedFilters, queue]">
          <p v-if="queue.data.value?.length === 0" :class="emptyStateClass">
            {{ emptyMessage }}
          </p>
          <div v-else :class="[cardClass, 'mt-6 overflow-x-auto']">
            <table class="w-full text-left text-sm">
              <thead class="text-xs text-slate-500 dark:text-slate-400">
                <tr class="border-b border-slate-200 dark:border-slate-800">
                  <th scope="col" class="w-10 py-2.5 pl-4">
                    <input
                      type="checkbox"
                      :checked="allSelected"
                      :aria-label="t('queue.bulk.selectAll')"
                      @change="toggleAll"
                    />
                  </th>
                  <th scope="col" class="px-4 py-2.5 font-medium whitespace-nowrap">
                    {{ t('queue.columns.key') }}
                  </th>
                  <th scope="col" class="px-4 py-2.5 font-medium whitespace-nowrap">
                    {{ t('queue.columns.summary') }}
                  </th>
                  <th scope="col" class="px-4 py-2.5 font-medium whitespace-nowrap">
                    {{ t('queue.columns.reporter') }}
                  </th>
                  <th scope="col" class="px-4 py-2.5 font-medium whitespace-nowrap">
                    {{ t('queue.columns.priority') }}
                  </th>
                  <th scope="col" class="px-4 py-2.5 font-medium whitespace-nowrap">
                    {{ t('queue.columns.assignee') }}
                  </th>
                  <th scope="col" class="px-4 py-2.5 font-medium whitespace-nowrap">
                    {{ t('queue.columns.status') }}
                  </th>
                  <th scope="col" class="px-4 py-2.5 font-medium whitespace-nowrap">
                    {{ t('queue.columns.sla') }}
                  </th>
                  <th scope="col" class="px-4 py-2.5 font-medium whitespace-nowrap">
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
                  <td class="py-3 pl-4">
                    <input
                      type="checkbox"
                      :checked="chosen.has(request.key)"
                      :aria-label="t('queue.bulk.select', { key: request.key })"
                      @change="toggle(request.key)"
                    />
                  </td>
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
                    <span
                      class="flex items-center gap-1.5 truncate text-xs text-slate-500 dark:text-slate-400"
                    >
                      <WorkCategoryBadge
                        v-if="request.workCategory !== 'SERVICE_REQUEST'"
                        :category="request.workCategory"
                      />
                      {{ request.requestTypeName }}
                    </span>
                    <ul v-if="request.labels.length > 0" class="mt-1 flex flex-wrap gap-1">
                      <li
                        v-for="label in request.labels"
                        :key="label"
                        class="rounded-full bg-slate-100 px-2 py-0.5 text-xs text-slate-600 dark:bg-slate-800 dark:text-slate-300"
                      >
                        {{ label }}
                      </li>
                    </ul>
                  </td>
                  <td class="px-4 py-3 whitespace-nowrap">
                    {{ request.reporter.displayName }}
                    <span
                      v-if="request.reporterOrganizations.length > 0"
                      class="block max-w-48 truncate text-xs text-slate-500 dark:text-slate-400"
                      data-test="reporter-organizations"
                      :title="
                        request.reporterOrganizations
                          .map((organization) => organization.name)
                          .join('、')
                      "
                    >
                      {{
                        request.reporterOrganizations
                          .map((organization) => organization.name)
                          .join('、')
                      }}
                    </span>
                  </td>
                  <td class="px-4 py-3 whitespace-nowrap">
                    <PriorityLabel :priority="request.priority" />
                  </td>
                  <td class="px-4 py-3 whitespace-nowrap">
                    <span v-if="request.assignee">{{ request.assignee.displayName }}</span>
                    <span v-else class="text-slate-400">{{ t('queue.unassigned') }}</span>
                  </td>
                  <td class="px-4 py-3 whitespace-nowrap">
                    <StatusBadge :status="request.status" />
                  </td>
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
          <p
            v-if="queue.data.value?.length === QUEUE_LIMIT"
            class="mt-3 text-sm text-slate-500 dark:text-slate-400"
          >
            {{ t('queue.limited', { count: QUEUE_LIMIT }) }}
          </p>
        </QueryState>
      </div>
    </div>
  </section>
</template>
