<script setup lang="ts">
import { computed, ref, watch } from 'vue'
import { useI18n } from 'vue-i18n'
import { HttpError } from '@/shared/api/http'
import { cardClass, primaryButtonClass } from '@/shared/ui/classes'
import QueryState from '@/shared/ui/QueryState.vue'
import SlaGoalTable from './SlaGoalTable.vue'
import { useSaveTypeGoals, useTypeGoals } from './sla-goals-api'
import {
  draftFrom,
  goalsOf,
  isValidDraft,
  LONGEST_GOAL_HOURS,
  type GoalsDraft,
} from './sla-goals-draft'
import { useSlaMetrics } from './sla-metrics-api'

const props = defineProps<{ itServiceKey: string; requestTypeId: string }>()

const { t } = useI18n()
const metrics = useSlaMetrics(() => props.itServiceKey)
const goals = useTypeGoals(
  () => props.itServiceKey,
  () => props.requestTypeId,
)
const save = useSaveTypeGoals(
  () => props.itServiceKey,
  () => props.requestTypeId,
)

const saved = computed(
  () => metrics.data.value?.metrics.filter((metric) => metric.id !== null) ?? [],
)
const draft = ref<GoalsDraft | null>(null)
const baseline = ref('')

watch(
  [() => goals.data.value, saved],
  ([current, shown]) => {
    if (current === undefined || metrics.data.value === undefined) return
    draft.value = draftFrom(
      current.goals,
      shown.map((metric) => metric.id ?? ''),
    )
    baseline.value = JSON.stringify(goalsOf(draft.value))
  },
  { immediate: true },
)

const dirty = computed(
  () => draft.value !== null && JSON.stringify(goalsOf(draft.value)) !== baseline.value,
)
const valid = computed(() => draft.value !== null && isValidDraft(draft.value))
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
  save.mutate({ goals: goalsOf(draft.value) })
}
</script>

<template>
  <QueryState :queries="[metrics, goals]">
    <form v-if="draft" class="max-w-3xl space-y-6" @submit.prevent="submit">
      <div :class="[cardClass, 'overflow-x-auto p-5']">
        <p class="text-sm text-slate-500 dark:text-slate-400">
          {{ t('itServiceAdmin.sla.typeLead') }}
        </p>
        <p v-if="saved.length === 0" class="mt-4 text-sm text-slate-500 dark:text-slate-400">
          {{ t('itServiceAdmin.sla.noMetrics') }}
        </p>
        <SlaGoalTable v-else v-model="draft" :metrics="saved" class="mt-4" />
        <p class="mt-3 text-xs text-slate-500 dark:text-slate-400">
          {{ t('itServiceAdmin.sla.hint', { longest: LONGEST_GOAL_HOURS }) }}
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
          {{ t('itServiceAdmin.sla.saved') }}
        </span>
        <p v-if="dirty && !valid" class="w-full text-sm text-red-600 dark:text-red-400">
          {{ t('itServiceAdmin.sla.invalid', { longest: LONGEST_GOAL_HOURS }) }}
        </p>
        <p v-if="saveError" role="alert" class="w-full text-sm text-red-600 dark:text-red-400">
          {{ saveError }}
        </p>
      </div>
    </form>
  </QueryState>
</template>
