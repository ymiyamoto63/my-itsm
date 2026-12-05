<script setup lang="ts">
import { computed, ref, watch } from 'vue'
import { useI18n } from 'vue-i18n'
import { slaMetrics } from '@/features/service-desk/queue'
import { PriorityLabel, priorities } from '@/features/service-desk/request'
import { HttpError } from '@/shared/api/http'
import { cardClass, inputClass, primaryButtonClass } from '@/shared/ui/classes'
import QueryState from '@/shared/ui/QueryState.vue'
import { useSavePlanSla, type PlanSla } from './plan-sla-api'
import { planDraftFrom, planInputFrom, type PlanSlaDraft } from './plan-sla-draft'
import { draftFrom, isValidHours, LONGEST_GOAL_HOURS } from './sla-goals-draft'
import { useSlaGoals } from './sla-goals-api'
import { useSlaMetrics } from './sla-metrics-api'

const props = defineProps<{ supportDeskKey: string; plan: PlanSla }>()

const { t } = useI18n()
const supportDeskGoals = useSlaGoals(() => props.supportDeskKey)
const metrics = useSlaMetrics(() => props.supportDeskKey)
const save = useSavePlanSla(
  () => props.supportDeskKey,
  () => props.plan.planId,
)

const inherited = computed(() =>
  supportDeskGoals.data.value === undefined ? null : draftFrom(supportDeskGoals.data.value),
)
const metricNames = computed(() => (metrics.data.value?.metrics ?? []).map((metric) => metric.name))
const metricPlaceholder = (metric: string, priority: string) => {
  const goal = metrics.data.value?.metrics
    .find((found) => found.name === metric)
    ?.goals.find((found) => found.priority === priority)
  return goal === undefined ? '' : String(goal.targetMinutes / 60)
}

const draft = ref<PlanSlaDraft | null>(null)
const baseline = ref('')

watch(
  [() => props.plan, metricNames],
  ([plan, names]) => {
    if (metrics.data.value === undefined) return
    draft.value = planDraftFrom(plan, names)
    baseline.value = JSON.stringify(planInputFrom(draft.value))
  },
  { immediate: true },
)

const dirty = computed(
  () => draft.value !== null && JSON.stringify(planInputFrom(draft.value)) !== baseline.value,
)
const valid = computed(() => {
  const current = draft.value
  if (current === null) return false
  return (
    slaMetrics.every((metric) =>
      priorities.every((priority) => isValidHours(current.goals[metric][priority])),
    ) &&
    Object.values(current.metricGoals).every((byPriority) =>
      priorities.every((priority) => isValidHours(byPriority[priority])),
    )
  )
})
const canSave = computed(() => dirty.value && valid.value && !save.isPending.value)
const saveError = computed(() => {
  const error = save.error.value
  if (error === null) return null
  return error instanceof HttpError && error.detail !== undefined
    ? error.detail
    : t('common.saveFailed')
})

function submit() {
  if (draft.value === null) return
  save.mutate(planInputFrom(draft.value))
}
</script>

<template>
  <QueryState :queries="[metrics]">
    <form v-if="draft" class="max-w-3xl space-y-6" @submit.prevent="submit">
      <div :class="[cardClass, 'space-y-4 p-5']">
        <p class="text-sm text-slate-500 dark:text-slate-400">
          {{ t('supportDeskAdmin.planSla.lead') }}
        </p>
        <fieldset class="space-y-2">
          <legend class="text-sm font-medium">{{ t('supportDeskAdmin.planSla.calendar') }}</legend>
          <label class="flex items-center gap-2 text-sm">
            <input v-model="draft.aroundTheClock" type="radio" :value="false" />
            {{ t('supportDeskAdmin.planSla.calendars.SUPPORT_DESK') }}
          </label>
          <label class="flex items-center gap-2 text-sm">
            <input v-model="draft.aroundTheClock" type="radio" :value="true" />
            {{ t('supportDeskAdmin.planSla.calendars.ALWAYS') }}
          </label>
        </fieldset>
      </div>

      <div :class="[cardClass, 'overflow-x-auto p-5']">
        <h3 class="text-sm font-semibold">{{ t('supportDeskAdmin.planSla.goals') }}</h3>
        <table class="mt-4 w-full text-left text-sm">
          <thead class="text-xs text-slate-500 dark:text-slate-400">
            <tr>
              <th scope="col" class="py-2 pr-4 font-medium">
                {{ t('supportDeskAdmin.sla.priority') }}
              </th>
              <th
                v-for="metric in slaMetrics"
                :key="metric"
                scope="col"
                class="py-2 pr-4 font-medium"
              >
                {{ t(`supportDeskAdmin.sla.metrics.${metric}`) }}
              </th>
              <th
                v-for="metric in metricNames"
                :key="metric"
                scope="col"
                class="py-2 pr-4 font-medium"
              >
                {{ metric }}
              </th>
            </tr>
          </thead>
          <tbody class="divide-y divide-slate-100 dark:divide-slate-800">
            <tr v-for="priority in priorities" :key="priority">
              <th scope="row" class="py-2 pr-4 font-normal">
                <PriorityLabel :priority="priority" />
              </th>
              <td v-for="metric in slaMetrics" :key="metric" class="py-2 pr-4">
                <div class="w-24">
                  <input
                    v-model="draft.goals[metric][priority]"
                    inputmode="decimal"
                    :aria-label="
                      t('supportDeskAdmin.sla.goalLabel', {
                        metric: t(`supportDeskAdmin.sla.metrics.${metric}`),
                        priority: t(`request.priority.${priority}`),
                      })
                    "
                    :aria-invalid="!isValidHours(draft.goals[metric][priority])"
                    :placeholder="inherited?.[metric][priority] ?? ''"
                    :class="inputClass"
                  />
                </div>
              </td>
              <td v-for="metric in metricNames" :key="metric" class="py-2 pr-4">
                <div v-if="draft.metricGoals[metric]" class="w-24">
                  <input
                    v-model="draft.metricGoals[metric][priority]"
                    inputmode="decimal"
                    :aria-label="
                      t('supportDeskAdmin.planSla.metricGoalLabel', {
                        metric,
                        priority: t(`request.priority.${priority}`),
                      })
                    "
                    :aria-invalid="!isValidHours(draft.metricGoals[metric][priority])"
                    :placeholder="metricPlaceholder(metric, priority)"
                    :class="inputClass"
                  />
                </div>
              </td>
            </tr>
          </tbody>
        </table>
        <p class="mt-3 text-xs text-slate-500 dark:text-slate-400">
          {{ t('supportDeskAdmin.planSla.hint', { longest: LONGEST_GOAL_HOURS }) }}
        </p>
      </div>

      <div class="flex flex-wrap items-center gap-3">
        <button type="submit" :class="primaryButtonClass" :disabled="!canSave">
          {{ save.isPending.value ? t('common.saving') : t('common.save') }}
        </button>
        <span v-if="dirty" class="text-sm text-amber-700 dark:text-amber-400">
          {{ t('common.unsaved') }}
        </span>
        <span
          v-else-if="save.isSuccess.value"
          role="status"
          class="text-sm text-emerald-700 dark:text-emerald-400"
        >
          {{ t('supportDeskAdmin.sla.saved') }}
        </span>
        <p v-if="dirty && !valid" class="w-full text-sm text-red-600 dark:text-red-400">
          {{ t('supportDeskAdmin.sla.invalid', { longest: LONGEST_GOAL_HOURS }) }}
        </p>
        <p v-if="saveError" role="alert" class="w-full text-sm text-red-600 dark:text-red-400">
          {{ saveError }}
        </p>
      </div>
    </form>
  </QueryState>
</template>
