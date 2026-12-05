<script setup lang="ts">
import { computed, ref, watch } from 'vue'
import { useI18n } from 'vue-i18n'
import { slaMetrics } from '@/features/service-desk/queue'
import { PriorityLabel, priorities } from '@/features/service-desk/request'
import { HttpError } from '@/shared/api/http'
import { cardClass, inputClass, primaryButtonClass } from '@/shared/ui/classes'
import QueryState from '@/shared/ui/QueryState.vue'
import { useSaveSlaGoals, useSlaGoals } from './sla-goals-api'
import {
  draftFrom,
  isValidHours,
  LONGEST_GOAL_HOURS,
  toInput,
  type SlaGoalsDraft,
} from './sla-goals-draft'

const props = defineProps<{ supportDeskKey: string; requestTypeId: string | null }>()

const { t } = useI18n()
const goals = useSlaGoals(
  () => props.supportDeskKey,
  () => props.requestTypeId,
)
const supportDeskGoals = useSlaGoals(() => props.supportDeskKey)
const save = useSaveSlaGoals(
  () => props.supportDeskKey,
  () => props.requestTypeId,
)
const inherited = computed(() =>
  props.requestTypeId === null || supportDeskGoals.data.value === undefined
    ? null
    : draftFrom(supportDeskGoals.data.value),
)

const draft = ref<SlaGoalsDraft | null>(null)
const baseline = ref('')

watch(
  () => goals.data.value,
  (current) => {
    if (current === undefined) return
    draft.value = draftFrom(current)
    baseline.value = JSON.stringify(toInput(draft.value))
  },
  { immediate: true },
)

const dirty = computed(
  () => draft.value !== null && JSON.stringify(toInput(draft.value)) !== baseline.value,
)
const valid = computed(
  () =>
    draft.value !== null &&
    slaMetrics.every((metric) =>
      priorities.every((priority) => isValidHours(draft.value?.[metric][priority] ?? '')),
    ),
)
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
  save.mutate(toInput(draft.value))
}
</script>

<template>
  <QueryState :queries="[goals]">
    <form v-if="draft" class="max-w-3xl space-y-6" @submit.prevent="submit">
      <div :class="[cardClass, 'overflow-x-auto p-5']">
        <p class="text-sm text-slate-500 dark:text-slate-400">
          {{
            requestTypeId === null
              ? t('supportDeskAdmin.sla.lead')
              : t('supportDeskAdmin.sla.typeLead')
          }}
        </p>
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
            </tr>
          </thead>
          <tbody class="divide-y divide-slate-100 dark:divide-slate-800">
            <tr v-for="priority in priorities" :key="priority" data-test="sla-goal-row">
              <th scope="row" class="py-2 pr-4 font-normal">
                <PriorityLabel :priority="priority" />
              </th>
              <td v-for="metric in slaMetrics" :key="metric" class="py-2 pr-4">
                <div class="flex items-center gap-2">
                  <div class="w-24">
                    <input
                      v-model="draft[metric][priority]"
                      inputmode="decimal"
                      :aria-label="
                        t('supportDeskAdmin.sla.goalLabel', {
                          metric: t(`supportDeskAdmin.sla.metrics.${metric}`),
                          priority: t(`request.priority.${priority}`),
                        })
                      "
                      :aria-invalid="!isValidHours(draft[metric][priority])"
                      :placeholder="inherited?.[metric][priority] ?? ''"
                      :class="inputClass"
                    />
                  </div>
                  <span class="text-xs text-slate-500">{{ t('supportDeskAdmin.sla.hours') }}</span>
                </div>
              </td>
            </tr>
          </tbody>
        </table>
        <p class="mt-3 text-xs text-slate-500 dark:text-slate-400">
          {{ t('supportDeskAdmin.sla.hint', { longest: LONGEST_GOAL_HOURS }) }}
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
