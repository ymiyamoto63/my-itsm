<script setup lang="ts">
import { ServiceMarkFor } from '@/features/platform/it-service'
import { computed, ref, watch } from 'vue'
import { useI18n } from 'vue-i18n'
import { useRoute, useRouter, type LocationQueryRaw } from 'vue-router'
import { PriorityLabel, StatusBadge, WorkCategoryBadge } from '@/features/service-desk/request'
import PersonAvatar from '@/shared/ui/PersonAvatar.vue'
import RelativeTime from '@/shared/ui/RelativeTime.vue'
import {
  cardClass,
  inputClass,
  quietButtonClass,
  secondaryButtonClass,
  tableHeadClass,
} from '@/shared/ui/classes'
import { linkTo } from '@/shared/api/http'
import EmptyState from '@/shared/ui/EmptyState.vue'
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
  filterToApiQuery,
  filterToQuery,
  presetFilter,
  queueViews,
  sameFilter,
  type QueueFilter,
  type QueueView,
} from './queue-filter'
import AppPage from '@/shared/ui/AppPage.vue'
import ShortcutHelp from '@/shared/ui/ShortcutHelp.vue'
import { useKeyboardShortcuts } from '@/shared/ui/shortcuts'
import { rememberQueue } from './queue-order'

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
watch(
  () => queue.data.value,
  (requests) => {
    if (requests) rememberQueue(requests.map((request) => request.key))
  },
  { immediate: true },
)

function focusRow(step: number) {
  const links = [...document.querySelectorAll<HTMLElement>('[data-test="queue-request-link"]')]
  const current = links.findIndex((link) => link === document.activeElement)
  const target = current === -1 ? 0 : Math.min(Math.max(current + step, 0), links.length - 1)
  links[target]?.focus()
}

const shortcuts = computed(() => [
  {
    key: 'j',
    label: t('queue.shortcuts.down'),
    run: () => {
      focusRow(1)
    },
  },
  {
    key: 'k',
    label: t('queue.shortcuts.up'),
    run: () => {
      focusRow(-1)
    },
  },
])
const { helpOpen } = useKeyboardShortcuts(() => shortcuts.value)
const exportHref = computed(() => {
  if (filter.value === null) return null
  return linkTo('/api/queue/export', {
    query: {
      ...filterToApiQuery(filter.value),
      zone: Intl.DateTimeFormat().resolvedOptions().timeZone,
    },
  })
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

const currentView = computed(() => {
  if (savedId.value !== null) return `saved:${savedId.value}`
  return isCustom.value ? CUSTOM_VIEW : `view:${preset.value.toLowerCase()}`
})

function openView(choice: string) {
  const [kind, value] = choice.split(':')
  if (kind === 'saved' && value !== undefined) void router.push({ query: { saved: value } })
  if (kind === 'view' && value !== undefined) void router.push({ query: { view: value } })
}

const emptyMessage = computed(() =>
  !isCustom.value && savedId.value === null
    ? t(`queue.empty.${preset.value}`)
    : t('queue.empty.FILTERED'),
)
</script>

<template>
  <AppPage width="full" :title="t('queue.title')" :lead="t('queue.lead')">
    <template #actions>
      <RouterLink :to="{ name: 'raise-on-behalf' }" :class="secondaryButtonClass">
        {{ t('onBehalf.open') }}
      </RouterLink>
    </template>

    <div class="mt-6 grid gap-4 2xl:grid-cols-[14rem_minmax(0,1fr)] 2xl:gap-6">
      <label class="block text-sm 2xl:hidden">
        <span class="text-xs font-medium text-muted">{{ t('queue.views.title') }}</span>
        <select
          :value="currentView"
          :class="[inputClass, 'mt-1']"
          @change="openView(($event.target as HTMLSelectElement).value)"
        >
          <option v-for="view in queueViews" :key="view" :value="`view:${view.toLowerCase()}`">
            {{ t(`queue.views.${view}`) }}
          </option>
          <option
            v-for="saved in savedFilters.data.value"
            :key="saved.id"
            :value="`saved:${saved.id}`"
          >
            {{ saved.name }}
          </option>
          <option v-if="currentView === CUSTOM_VIEW" :value="CUSTOM_VIEW">
            {{ t('queue.views.custom') }}
          </option>
        </select>
      </label>
      <nav :aria-label="t('queue.views.title')" class="hidden space-y-4 text-sm 2xl:block">
        <ul class="space-y-1">
          <li v-for="view in queueViews" :key="view">
            <RouterLink
              :to="{ name: 'queue', query: { view: view.toLowerCase() } }"
              :aria-current="isActivePreset(view) ? 'page' : undefined"
              :class="[
                'block rounded-lg px-3 py-2 transition',
                isActivePreset(view)
                  ? 'bg-surface font-semibold text-primary-strong shadow-xs ring-1 ring-line'
                  : 'text-secondary hover:bg-surface',
              ]"
            >
              {{ t(`queue.views.${view}`) }}
            </RouterLink>
          </li>
        </ul>
        <div>
          <h2 class="px-3 text-xs font-semibold text-muted">
            {{ t('queue.saved.title') }}
          </h2>
          <p v-if="savedFilters.data.value?.length === 0" class="mt-1 px-3 text-xs text-muted">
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
                    ? 'bg-surface font-semibold text-primary-strong shadow-xs ring-1 ring-line'
                    : 'text-secondary hover:bg-surface',
                ]"
              >
                {{ saved.name }}
                <span v-if="!saved.mine" class="block text-xs font-normal text-muted">
                  {{ t('queue.saved.sharedBy', { name: saved.owner.displayName }) }}
                </span>
                <span v-else-if="saved.shared" class="block text-xs font-normal text-muted">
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
          <ShortcutHelp v-model:open="helpOpen" :shortcuts="shortcuts" class="ml-auto" />
          <p v-if="saveFilter.isError.value" role="alert" class="w-full text-sm text-danger">
            {{ t('common.saveFailed') }}
          </p>
          <p v-if="deleteFilter.isError.value" role="alert" class="w-full text-sm text-danger">
            {{ t('common.deleteFailed') }}
          </p>
        </div>

        <BulkBar :selected="selected" @clear="chosen = new Set()" />

        <QueryState :queries="[savedFilters, queue]">
          <EmptyState v-if="queue.data.value?.length === 0" class="mt-6" :message="emptyMessage">
            <RouterLink
              v-if="isActivePreset('MINE')"
              :to="{ name: 'queue', query: { view: 'unassigned' } }"
              :class="secondaryButtonClass"
            >
              {{ t('queue.empty.seeUnassigned') }}
            </RouterLink>
            <RouterLink
              v-else-if="!isActivePreset('OPEN')"
              :to="{ name: 'queue', query: { view: 'open' } }"
              :class="secondaryButtonClass"
            >
              {{ t('queue.empty.seeAllOpen') }}
            </RouterLink>
          </EmptyState>
          <div v-else :class="[cardClass, 'mt-6 overflow-x-auto']">
            <table class="w-full text-left text-sm">
              <thead :class="tableHeadClass">
                <tr class="border-b border-line">
                  <th scope="col" class="w-10 py-2.5 pl-4">
                    <input
                      type="checkbox"
                      :checked="allSelected"
                      :aria-label="t('queue.bulk.selectAll')"
                      @change="toggleAll"
                    />
                  </th>
                  <th scope="col" class="px-3 py-2.5 font-medium whitespace-nowrap">
                    {{ t('queue.columns.key') }}
                  </th>
                  <th scope="col" class="px-3 py-2.5 font-medium whitespace-nowrap">
                    {{ t('queue.columns.summary') }}
                  </th>
                  <th scope="col" class="px-3 py-2.5 font-medium whitespace-nowrap">
                    {{ t('queue.columns.reporter') }}
                  </th>
                  <th scope="col" class="px-3 py-2.5 font-medium whitespace-nowrap">
                    {{ t('queue.columns.priority') }}
                  </th>
                  <th scope="col" class="px-3 py-2.5 font-medium whitespace-nowrap">
                    {{ t('queue.columns.assignee') }}
                  </th>
                  <th scope="col" class="px-3 py-2.5 font-medium whitespace-nowrap">
                    {{ t('queue.columns.status') }}
                  </th>
                  <th scope="col" class="px-3 py-2.5 font-medium whitespace-nowrap">
                    {{ t('queue.columns.sla') }}
                  </th>
                </tr>
              </thead>
              <tbody class="divide-y divide-line">
                <tr
                  v-for="request in queue.data.value"
                  :key="request.key"
                  class="transition hover:bg-sunken/50"
                >
                  <td class="py-3 pl-4">
                    <input
                      type="checkbox"
                      :checked="chosen.has(request.key)"
                      :aria-label="t('queue.bulk.select', { key: request.key })"
                      @change="toggle(request.key)"
                    />
                  </td>
                  <td class="px-3 py-3 font-mono text-xs whitespace-nowrap text-muted">
                    <span class="flex items-center gap-2">
                      <ServiceMarkFor :it-service-key="request.itServiceKey" size="sm" />
                      {{ request.key }}
                    </span>
                    <span class="mt-1 block pl-7 font-sans" data-test="updated-at">
                      <RelativeTime :at="request.updatedAt" />
                    </span>
                  </td>
                  <td class="w-full max-w-0 min-w-40 px-3 py-3">
                    <RouterLink
                      :to="{ name: 'queue-request', params: { requestKey: request.key } }"
                      data-test="queue-request-link"
                      class="block truncate font-medium hover:text-primary-strong hover:underline"
                    >
                      {{ request.summary }}
                    </RouterLink>
                    <span class="flex items-center gap-1.5 truncate text-xs text-muted">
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
                        class="rounded-full bg-sunken px-2 py-0.5 text-xs text-secondary"
                      >
                        {{ label }}
                      </li>
                    </ul>
                  </td>
                  <td class="px-3 py-3 whitespace-nowrap">
                    <span class="flex items-center gap-2">
                      <PersonAvatar :name="request.reporter.displayName" />
                      {{ request.reporter.displayName }}
                    </span>
                    <span
                      v-if="request.reporterOrganizations.length > 0"
                      class="block max-w-48 truncate pl-8 text-xs text-muted"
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
                  <td class="px-3 py-3 whitespace-nowrap">
                    <PriorityLabel :priority="request.priority" />
                  </td>
                  <td class="px-3 py-3 whitespace-nowrap">
                    <span v-if="request.assignee" class="flex items-center gap-2">
                      <PersonAvatar :name="request.assignee.displayName" />
                      {{ request.assignee.displayName }}
                    </span>
                    <span v-else class="text-faint">{{ t('queue.unassigned') }}</span>
                  </td>
                  <td class="px-3 py-3 whitespace-nowrap">
                    <StatusBadge :status="request.status" />
                  </td>
                  <td class="px-3 py-3">
                    <span class="flex flex-col items-start gap-1">
                      <SlaBadge
                        v-for="clock in urgentClocks(request.key)"
                        :key="clock.metric"
                        :clock="clock"
                      />
                    </span>
                  </td>
                </tr>
              </tbody>
            </table>
          </div>
          <p v-if="queue.data.value?.length === QUEUE_LIMIT" class="mt-3 text-sm text-muted">
            {{ t('queue.limited', { count: QUEUE_LIMIT }) }}
          </p>
        </QueryState>
      </div>
    </div>
  </AppPage>
</template>
