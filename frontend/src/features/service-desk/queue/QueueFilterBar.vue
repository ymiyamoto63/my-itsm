<script setup lang="ts">
import { computed, ref, watch } from 'vue'
import { useI18n } from 'vue-i18n'
import {
  useItServices,
  useRequestTypesOf,
  workCategories,
  type WorkCategory,
} from '@/features/platform/it-service'
import {
  priorities,
  statusCategories,
  useStaff,
  type Priority,
  type StatusCategory,
} from '@/features/service-desk/request'
import { useOrganizations } from '@/features/platform/organization'
import { useCatalogPlans } from '@/features/configuration/service-catalog'
import { useTeamsOf } from '@/features/platform/team'
import { inlineInputClass, quietButtonClass, secondaryButtonClass } from '@/shared/ui/classes'
import { useDebounced } from '@/shared/ui/debounced'
import { useLabelSuggestions } from './api'
import FilterMenu from './FilterMenu.vue'
import {
  createdWithinChoices,
  activeConditionCount,
  emptyFilter,
  notUpdatedForChoices,
  queueOrders,
  sameFilter,
  slaConditions,
  type QueueFilter,
  type QueueOrder,
} from './queue-filter'

const filter = defineModel<QueueFilter>({ required: true })

const { t } = useI18n()
const itServices = useItServices()
const staff = useStaff()
const requestTypes = useRequestTypesOf(() => filter.value.itServices)
const teams = useTeamsOf(() => filter.value.itServices)
const organizations = useOrganizations()
const plans = useCatalogPlans()

const ME = 'me'
const NOBODY = 'none'

const itServiceOptions = computed(() =>
  (itServices.data.value ?? []).map((itService) => ({
    value: itService.key,
    label: itService.name,
  })),
)
const requestTypeOptions = computed(() =>
  requestTypes.value.map(({ itService, type }) => ({
    value: type.id,
    label: filter.value.itServices.length > 1 ? `${itService}: ${type.name}` : type.name,
  })),
)
const workCategoryOptions = workCategories.map((category) => ({
  value: category,
  label: t(`request.workCategory.${category}`),
}))
const statusOptions = statusCategories.map((status) => ({
  value: status,
  label: t(`request.category.${status}`),
}))
const priorityOptions = priorities.map((priority) => ({
  value: priority,
  label: t(`request.priority.${priority}`),
}))
const assigneeOptions = computed(() => [
  { value: ME, label: t('queue.filter.me') },
  { value: NOBODY, label: t('queue.unassigned') },
  ...(staff.data.value ?? []).map((member) => ({ value: member.id, label: member.displayName })),
])
const teamOptions = computed(() =>
  teams.value.map(({ itService, team }) => ({
    value: team.id,
    label: filter.value.itServices.length > 1 ? `${itService}: ${team.name}` : team.name,
  })),
)
const organizationOptions = computed(() =>
  (organizations.data.value ?? []).map((organization) => ({
    value: organization.id,
    label: organization.name,
  })),
)
const planOptions = computed(() =>
  (plans.data.value ?? []).map((plan) => ({
    value: plan.id,
    label: t('queue.filter.planOption', { service: plan.serviceName, plan: plan.name }),
  })),
)
const labels = useLabelSuggestions('')
const labelOptions = computed(() =>
  [...new Set([...(labels.data.value ?? []), ...filter.value.labels])].map((label) => ({
    value: label,
    label,
  })),
)
const slaOptions = slaConditions
  .filter((condition) => condition !== 'ANY')
  .map((condition) => ({ value: condition, label: t(`queue.filter.slaConditions.${condition}`) }))

function update(change: Partial<QueueFilter>) {
  filter.value = { ...filter.value, ...change }
}

const selectedItServices = computed({
  get: () => filter.value.itServices,
  set: (itServices: string[]) => {
    const known = new Set(
      requestTypes.value
        .filter((entry) => itServices.includes(entry.itService))
        .map((entry) => entry.type.id),
    )
    const knownTeams = new Set(
      teams.value
        .filter((entry) => itServices.includes(entry.itService))
        .map((entry) => entry.team.id),
    )
    update({
      itServices,
      requestTypes: filter.value.requestTypes.filter((id) => known.has(id)),
      teams: filter.value.teams.filter((id) => knownTeams.has(id)),
    })
  },
})
const selectedRequestTypes = computed({
  get: () => filter.value.requestTypes,
  set: (requestTypes: string[]) => {
    update({ requestTypes })
  },
})
const selectedWorkCategories = computed({
  get: () => filter.value.workCategories,
  set: (values: string[]) => {
    update({ workCategories: values as WorkCategory[] })
  },
})
const selectedStatuses = computed({
  get: () => filter.value.statuses,
  set: (statuses: string[]) => {
    update({ statuses: statuses as StatusCategory[] })
  },
})
const selectedPriorities = computed({
  get: () => filter.value.priorities,
  set: (values: string[]) => {
    update({ priorities: values as Priority[] })
  },
})
const selectedAssignees = computed({
  get: () => [
    ...(filter.value.assignees.me ? [ME] : []),
    ...(filter.value.assignees.unassigned ? [NOBODY] : []),
    ...filter.value.assignees.users,
  ],
  set: (tokens: string[]) => {
    update({
      assignees: {
        me: tokens.includes(ME),
        unassigned: tokens.includes(NOBODY),
        users: tokens.filter((token) => token !== ME && token !== NOBODY),
      },
    })
  },
})
const selectedTeams = computed({
  get: () => filter.value.teams,
  set: (values: string[]) => {
    update({ teams: values })
  },
})
const selectedOrganizations = computed({
  get: () => filter.value.organizations,
  set: (values: string[]) => {
    update({ organizations: values })
  },
})
const selectedPlans = computed({
  get: () => filter.value.plans,
  set: (values: string[]) => {
    update({ plans: values })
  },
})
const selectedLabels = computed({
  get: () => filter.value.labels,
  set: (values: string[]) => {
    update({ labels: values })
  },
})
const selectedSla = computed({
  get: () => (filter.value.sla === 'ANY' ? [] : [filter.value.sla]),
  set: (values: string[]) => {
    update({ sla: slaConditions.find((condition) => condition === values[0]) ?? 'ANY' })
  },
})

function useTypedField(field: 'text' | 'reporter') {
  const typed = ref(filter.value[field])
  const settled = useDebounced(typed)
  watch(settled, (value) => {
    if (value.trim() !== filter.value[field].trim()) update({ [field]: value })
  })
  watch(
    () => filter.value[field],
    (value) => {
      if (value.trim() !== typed.value.trim()) typed.value = value
    },
  )
  return typed
}
const typed = useTypedField('text')
const typedReporter = useTypedField('reporter')

const createdWithinOptions = createdWithinChoices.map((days) => ({
  value: String(days),
  label: t('queue.filter.createdWithinChoice', { days }),
}))
const notUpdatedForOptions = notUpdatedForChoices.map((days) => ({
  value: String(days),
  label: t('queue.filter.notUpdatedForChoice', { days }),
}))
function daysModel(field: 'createdWithinDays' | 'notUpdatedForDays') {
  return computed({
    get: () => {
      const days = filter.value[field]
      return days === null ? [] : [String(days)]
    },
    set: (values: string[]) => {
      update({ [field]: values[0] === undefined ? null : Number(values[0]) })
    },
  })
}
const selectedCreatedWithin = daysModel('createdWithinDays')
const selectedNotUpdatedFor = daysModel('notUpdatedForDays')
const order = computed({
  get: () => filter.value.order,
  set: (value: QueueOrder) => {
    update({ order: value })
  },
})

const isEmpty = computed(() => sameFilter(filter.value, emptyFilter()))
const conditions = computed(() => activeConditionCount(filter.value))
const conditionsOpen = ref(false)
</script>

<template>
  <div class="flex flex-wrap items-center gap-2" role="group" :aria-label="t('queue.filter.title')">
    <input
      v-model="typed"
      type="search"
      :aria-label="t('queue.filter.search')"
      :placeholder="t('queue.filter.search')"
      :class="[inlineInputClass, 'w-full sm:w-72']"
    />
    <button
      type="button"
      :class="[secondaryButtonClass, 'lg:hidden']"
      :aria-expanded="conditionsOpen"
      aria-controls="queue-conditions"
      @click="conditionsOpen = !conditionsOpen"
    >
      {{ t('queue.filter.conditions', { count: conditions }) }}
    </button>
    <div
      id="queue-conditions"
      :class="[
        conditionsOpen ? 'flex' : 'hidden',
        'w-full flex-wrap items-center gap-2 lg:contents',
      ]"
    >
      <FilterMenu
        v-model="selectedItServices"
        :label="t('queue.filter.itService')"
        :options="itServiceOptions"
      />
      <FilterMenu
        v-model="selectedRequestTypes"
        :label="t('queue.filter.requestType')"
        :options="requestTypeOptions"
        :empty-hint="t('queue.filter.pickItServiceFirst')"
      />
      <FilterMenu
        v-model="selectedWorkCategories"
        :label="t('queue.filter.workCategory')"
        :options="workCategoryOptions"
      />
      <FilterMenu
        v-model="selectedStatuses"
        :label="t('queue.filter.status')"
        :options="statusOptions"
      />
      <FilterMenu
        v-model="selectedPriorities"
        :label="t('queue.filter.priority')"
        :options="priorityOptions"
      />
      <FilterMenu
        v-model="selectedAssignees"
        :label="t('queue.filter.assignee')"
        :options="assigneeOptions"
      />
      <FilterMenu
        v-model="selectedTeams"
        :label="t('queue.filter.team')"
        :options="teamOptions"
        :empty-hint="t('queue.filter.pickItServiceFirst')"
      />
      <FilterMenu
        v-model="selectedOrganizations"
        :label="t('queue.filter.organization')"
        :options="organizationOptions"
        :empty-hint="t('queue.filter.noOrganizations')"
      />
      <FilterMenu
        v-model="selectedPlans"
        :label="t('queue.filter.plan')"
        :options="planOptions"
        :empty-hint="t('queue.filter.noPlans')"
      />
      <FilterMenu
        v-model="selectedLabels"
        :label="t('queue.filter.label')"
        :options="labelOptions"
        :empty-hint="t('queue.filter.noLabels')"
      />
      <FilterMenu
        v-model="selectedSla"
        :label="t('queue.filter.sla')"
        :options="slaOptions"
        single
      />
      <FilterMenu
        v-model="selectedCreatedWithin"
        :label="t('queue.filter.createdWithin')"
        :options="createdWithinOptions"
        single
      />
      <FilterMenu
        v-model="selectedNotUpdatedFor"
        :label="t('queue.filter.notUpdatedFor')"
        :options="notUpdatedForOptions"
        single
      />
      <input
        v-model="typedReporter"
        type="search"
        :aria-label="t('queue.filter.reporter')"
        :placeholder="t('queue.filter.reporter')"
        :class="[inlineInputClass, 'w-full sm:w-56']"
      />
      <select
        v-model="order"
        :aria-label="t('queue.filter.order')"
        :class="[inlineInputClass, 'w-full sm:w-auto']"
      >
        <option v-for="choice in queueOrders" :key="choice" :value="choice">
          {{ t(`queue.filter.orders.${choice}`) }}
        </option>
      </select>
      <button
        v-if="!isEmpty"
        type="button"
        :class="quietButtonClass"
        @click="filter = emptyFilter()"
      >
        {{ t('queue.filter.clear') }}
      </button>
    </div>
  </div>
</template>
