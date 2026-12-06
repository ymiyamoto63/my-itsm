<script setup lang="ts">
import { computed, ref } from 'vue'
import { useI18n } from 'vue-i18n'
import { useRoute, useRouter } from 'vue-router'
import { useCurrentUser } from '@/features/platform/auth'
import { useMyCompanies, useMyOrganizations } from '@/features/platform/organization'
import { useMyRequests, useSharingName } from '@/features/service-desk/request'
import AppIcon from '@/shared/ui/AppIcon.vue'
import { cardClass, emptyStateClass, inlineInputClass, quietButtonClass } from '@/shared/ui/classes'
import QueryState from '@/shared/ui/QueryState.vue'
import {
  countIn,
  filterRequests,
  inOrganization,
  inProgress,
  inView,
  progressFilters,
  requestViews,
  type ProgressFilter,
  type RequestView,
  type Viewer,
} from './my-requests'
import RequestList from './RequestList.vue'

const { t } = useI18n()
const route = useRoute()
const router = useRouter()
const requests = useMyRequests()
const organizations = useMyOrganizations()
const companies = useMyCompanies()
const sharingName = useSharingName()
const { data: user } = useCurrentUser()
const text = ref('')

const viewer = computed<Viewer | undefined>(() =>
  user.value === undefined || user.value === null
    ? undefined
    : {
        id: user.value.id,
        groupIds: [
          ...(organizations.data.value ?? []).map((organization) => organization.id),
          ...(companies.data.value ?? []).map((company) => company.id),
        ],
      },
)
const all = computed(() => requests.data.value ?? [])
const groups = computed(() => [
  ...(organizations.data.value ?? []).map((organization) => ({
    kind: 'ORGANIZATION' as const,
    ...organization,
  })),
  ...(companies.data.value ?? [])
    .filter((company) => all.value.some((request) => request.sharedWith?.id === company.id))
    .map((company) => ({ kind: 'COMPANY' as const, ...company })),
])
const hasOrganizations = computed(() => (organizations.data.value?.length ?? 0) > 0)

function queryValue<T extends string>(name: string, allowed: readonly T[], fallback: T): T {
  const value = route.query[name]
  return allowed.find((option) => option === value) ?? fallback
}

const view = computed<RequestView>(() =>
  hasOrganizations.value ? queryValue('view', requestViews, 'mine') : 'mine',
)
const progress = computed<ProgressFilter>(() => queryValue('progress', progressFilters, 'all'))
const organizationId = computed(() => {
  const value = route.query.org
  return groups.value.find((group) => group.id === value)?.id ?? null
})

function choose(change: { view?: RequestView; progress?: ProgressFilter; org?: string | null }) {
  const next = {
    view: change.view ?? view.value,
    progress: change.progress ?? progress.value,
    org: change.org === undefined ? organizationId.value : change.org,
  }
  void router.replace({
    query: {
      ...(next.view === 'mine' ? {} : { view: next.view }),
      ...(next.progress === 'all' ? {} : { progress: next.progress }),
      ...(next.view === 'organization' && next.org !== null ? { org: next.org } : {}),
    },
  })
}

function clearFilters() {
  text.value = ''
  choose({ progress: 'all', org: null })
}

function countView(option: RequestView) {
  const current = viewer.value
  return current === undefined
    ? 0
    : countIn(all.value, (request) => inView(request, option, current))
}

const narrowed = computed(() => {
  const current = viewer.value
  if (current === undefined) return []
  return filterRequests(
    all.value,
    { view: view.value, organizationId: organizationId.value, progress: 'all', text: text.value },
    current,
  )
})

function countProgress(option: ProgressFilter) {
  return countIn(narrowed.value, (request) => inProgress(request, option))
}

function countOrganization(id: string | null) {
  const current = viewer.value
  if (current === undefined) return 0
  return countIn(
    all.value,
    (request) => inView(request, 'organization', current) && inOrganization(request, id),
  )
}

const shown = computed(() =>
  narrowed.value.filter((request) => inProgress(request, progress.value)),
)
const viewIsEmpty = computed(() => countView(view.value) === 0)

function moveTab(event: KeyboardEvent) {
  const index = requestViews.indexOf(view.value)
  const step = event.key === 'ArrowRight' ? 1 : event.key === 'ArrowLeft' ? -1 : 0
  if (step === 0) return
  const next = requestViews[(index + step + requestViews.length) % requestViews.length]
  if (next === undefined) return
  choose({ view: next })
  const tab = document.getElementById(`requests-tab-${next}`)
  tab?.focus()
}

const segmentClass = (selected: boolean) => [
  'inline-flex items-center gap-1.5 rounded-md px-3 py-1 transition',
  selected
    ? 'bg-white font-medium shadow-xs dark:bg-slate-700'
    : 'text-slate-600 hover:text-slate-900 dark:text-slate-300 dark:hover:text-white',
]
const chipClass = (selected: boolean) => [
  'inline-flex items-center gap-1.5 rounded-full border px-3 py-1 text-sm transition',
  selected
    ? 'border-brand-500 bg-brand-50 font-medium text-brand-700 dark:border-brand-400 dark:bg-brand-500/15 dark:text-brand-100'
    : 'border-slate-200 text-slate-600 hover:bg-slate-50 dark:border-slate-700 dark:text-slate-300 dark:hover:bg-slate-800/50',
]
const countClass = 'rounded-full bg-slate-200/70 px-1.5 text-xs tabular-nums dark:bg-slate-700'
</script>

<template>
  <section class="mx-auto max-w-5xl px-4 py-10 sm:px-6">
    <h1 class="text-2xl font-bold">{{ t('portal.myRequests') }}</h1>

    <QueryState :queries="[requests, organizations, companies]">
      <div
        v-if="hasOrganizations"
        role="tablist"
        :aria-label="t('portal.views.label')"
        class="mt-6 flex gap-6 border-b border-slate-200 dark:border-slate-800"
      >
        <button
          v-for="option in requestViews"
          :id="`requests-tab-${option}`"
          :key="option"
          type="button"
          role="tab"
          :aria-selected="view === option"
          aria-controls="requests-panel"
          :tabindex="view === option ? 0 : -1"
          class="-mb-px inline-flex items-center gap-2 border-b-2 px-1 pb-3 text-sm transition"
          :class="
            view === option
              ? 'border-brand-600 font-semibold text-slate-900 dark:border-brand-400 dark:text-white'
              : 'border-transparent text-slate-500 hover:text-slate-800 dark:text-slate-400 dark:hover:text-slate-200'
          "
          @keydown="moveTab"
          @click="choose({ view: option, org: null })"
        >
          <AppIcon :name="option === 'mine' ? 'user' : 'building'" />
          {{ t(`portal.views.${option}`) }}
          <span :class="countClass">{{ countView(option) }}</span>
        </button>
      </div>

      <div
        id="requests-panel"
        :role="hasOrganizations ? 'tabpanel' : undefined"
        :aria-labelledby="hasOrganizations ? `requests-tab-${view}` : undefined"
      >
        <p class="mt-4 text-sm text-slate-500 dark:text-slate-400">
          {{ t(`portal.viewLead.${view}`) }}
        </p>

        <p v-if="viewIsEmpty" :class="emptyStateClass">{{ t(`portal.viewEmpty.${view}`) }}</p>
        <template v-else>
          <div class="mt-4 flex flex-wrap items-center gap-3">
            <label class="relative min-w-0 flex-1 basis-60">
              <span class="sr-only">{{ t('portal.searchRequests') }}</span>
              <span
                class="pointer-events-none absolute inset-y-0 left-3 flex items-center text-slate-400 [&_svg]:size-4"
              >
                <AppIcon name="search" />
              </span>
              <input
                v-model="text"
                type="search"
                :placeholder="t('portal.searchRequestsPlaceholder')"
                :class="[inlineInputClass, 'w-full pl-9']"
              />
            </label>
            <div
              role="radiogroup"
              :aria-label="t('portal.progress.label')"
              class="inline-flex rounded-lg bg-slate-100 p-0.5 text-sm dark:bg-slate-800"
            >
              <button
                v-for="option in progressFilters"
                :key="option"
                type="button"
                role="radio"
                :aria-checked="progress === option"
                :class="segmentClass(progress === option)"
                @click="choose({ progress: option })"
              >
                {{ t(`portal.progress.${option}`) }}
                <span class="text-xs text-slate-500 tabular-nums dark:text-slate-400">
                  {{ countProgress(option) }}
                </span>
              </button>
            </div>
          </div>

          <div
            v-if="view === 'organization' && groups.length > 1"
            role="radiogroup"
            :aria-label="t('portal.organizationFilter')"
            class="mt-3 flex flex-wrap gap-2"
          >
            <button
              type="button"
              role="radio"
              :aria-checked="organizationId === null"
              :class="chipClass(organizationId === null)"
              @click="choose({ org: null })"
            >
              {{ t('portal.allOrganizations') }}
              <span :class="countClass">{{ countOrganization(null) }}</span>
            </button>
            <button
              v-for="group in groups"
              :key="group.id"
              type="button"
              role="radio"
              :aria-checked="organizationId === group.id"
              :class="chipClass(organizationId === group.id)"
              @click="choose({ org: group.id })"
            >
              {{ sharingName(group) }}
              <span :class="countClass">{{ countOrganization(group.id) }}</span>
            </button>
          </div>

          <div v-if="shown.length === 0" :class="[emptyStateClass, 'space-y-3']">
            <p>{{ t('portal.noMatch') }}</p>
            <button type="button" :class="quietButtonClass" @click="clearFilters">
              {{ t('portal.clearFilters') }}
            </button>
          </div>
          <div v-else-if="user" :class="[cardClass, 'mt-4 overflow-hidden']">
            <RequestList :requests="shown" :viewer-id="user.id" />
          </div>
        </template>
      </div>
    </QueryState>
  </section>
</template>
