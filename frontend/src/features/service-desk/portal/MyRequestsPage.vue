<script setup lang="ts">
import { computed, ref } from 'vue'
import { useI18n } from 'vue-i18n'
import { useRoute, useRouter } from 'vue-router'
import { useCurrentUser } from '@/features/platform/auth'
import { useMyCompanies, useMyOrganizations } from '@/features/platform/organization'
import { useMyRequests, useSharingName } from '@/features/service-desk/request'
import AppIcon from '@/shared/ui/AppIcon.vue'
import {
  cardClass,
  inlineInputClass,
  primaryButtonClass,
  quietButtonClass,
} from '@/shared/ui/classes'
import { useDebounced } from '@/shared/ui/debounced'
import EmptyState from '@/shared/ui/EmptyState.vue'
import QueryState from '@/shared/ui/QueryState.vue'
import {
  countOf,
  myRequestsFilter,
  progressFilters,
  requestViews,
  type ProgressFilter,
  type RequestView,
} from './my-requests'
import RequestList from './RequestList.vue'
import AppPage from '@/shared/ui/AppPage.vue'

const { t } = useI18n()
const route = useRoute()
const router = useRouter()
const organizations = useMyOrganizations()
const companies = useMyCompanies()
const sharingName = useSharingName()
const { data: user } = useCurrentUser()
const text = ref('')
const settledText = useDebounced(text)

const hasOrganizations = computed(() => (organizations.data.value?.length ?? 0) > 0)

function queryValue<T extends string>(name: string, allowed: readonly T[], fallback: T): T {
  const value = route.query[name]
  return allowed.find((option) => option === value) ?? fallback
}

const view = computed<RequestView>(() =>
  hasOrganizations.value ? queryValue('view', requestViews, 'mine') : 'mine',
)
const progress = computed<ProgressFilter>(() => queryValue('progress', progressFilters, 'all'))
const chosenGroup = computed(() => {
  const value = route.query.org
  const known = [...(organizations.data.value ?? []), ...(companies.data.value ?? [])]
  return known.find((group) => group.id === value)?.id ?? null
})

const requests = useMyRequests(() =>
  myRequestsFilter({
    view: view.value,
    organizationId: chosenGroup.value,
    progress: progress.value,
    text: settledText.value,
  }),
)
const noCounts = { mine: 0, organization: 0, all: 0, open: 0, done: 0, groups: [] }
const counts = computed(() => requests.data.value?.counts ?? noCounts)
const groups = computed(() => [
  ...(organizations.data.value ?? []).map((organization) => ({
    kind: 'ORGANIZATION' as const,
    ...organization,
  })),
  ...(companies.data.value ?? [])
    .filter((company) => countOf(counts.value, company.id) > 0)
    .map((company) => ({ kind: 'COMPANY' as const, ...company })),
])
const organizationId = computed(
  () => groups.value.find((group) => group.id === chosenGroup.value)?.id ?? null,
)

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
  return option === 'mine' ? counts.value.mine : counts.value.organization
}

function countProgress(option: ProgressFilter) {
  return counts.value[option]
}

function countOrganization(id: string | null) {
  return id === null ? counts.value.organization : countOf(counts.value, id)
}

const shown = computed(() => requests.data.value?.requests ?? [])
const limited = computed(() => shown.value.length < countProgress(progress.value))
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
  selected ? 'bg-surface font-medium shadow-xs' : 'text-secondary hover:text-ink',
]
const chipClass = (selected: boolean) => [
  'inline-flex items-center gap-1.5 rounded-full border px-3 py-1 text-sm transition',
  selected
    ? 'border-primary bg-primary-soft font-medium text-primary-strong'
    : 'border-line text-secondary hover:bg-sunken/50',
]
const countClass = 'rounded-full bg-sunken-strong/70 px-1.5 text-xs tabular-nums'
</script>

<template>
  <AppPage :title="t('portal.myRequests')"
    ><QueryState :queries="[requests, organizations, companies]">
      <div
        v-if="hasOrganizations"
        role="tablist"
        :aria-label="t('portal.views.label')"
        class="mt-6 flex gap-6 border-b border-line"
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
              ? 'border-primary font-semibold text-ink'
              : 'border-transparent text-muted hover:text-ink-soft'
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
        <p class="mt-4 text-sm text-muted">
          {{ t(`portal.viewLead.${view}`) }}
        </p>

        <EmptyState v-if="viewIsEmpty" class="mt-6" :message="t(`portal.viewEmpty.${view}`)">
          <RouterLink :to="{ name: 'home' }" :class="primaryButtonClass">
            {{ t('portal.raiseRequest') }}
          </RouterLink>
        </EmptyState>
        <template v-else>
          <div class="mt-4 flex flex-wrap items-center gap-3">
            <label class="relative min-w-0 flex-1 basis-60">
              <span class="sr-only">{{ t('portal.searchRequests') }}</span>
              <span
                class="pointer-events-none absolute inset-y-0 left-3 flex items-center text-faint [&_svg]:size-4"
              >
                <AppIcon name="search" />
              </span>
              <input
                v-model="text"
                type="search"
                maxlength="200"
                :placeholder="t('portal.searchRequestsPlaceholder')"
                :class="[inlineInputClass, 'w-full pl-9']"
              />
            </label>
            <div
              role="radiogroup"
              :aria-label="t('portal.progress.label')"
              class="inline-flex rounded-lg bg-sunken p-0.5 text-sm"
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
                <span class="text-xs text-muted tabular-nums">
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

          <EmptyState v-if="shown.length === 0" class="mt-6" :message="t('portal.noMatch')">
            <button type="button" :class="quietButtonClass" @click="clearFilters">
              {{ t('portal.clearFilters') }}
            </button>
          </EmptyState>
          <template v-else-if="user">
            <div :class="[cardClass, 'mt-4 overflow-hidden']">
              <RequestList :requests="shown" :viewer-id="user.id" />
            </div>
            <p v-if="limited" class="mt-3 text-xs text-muted">
              {{ t('portal.limited', { count: shown.length }) }}
            </p>
          </template>
        </template>
      </div>
    </QueryState>
  </AppPage>
</template>
