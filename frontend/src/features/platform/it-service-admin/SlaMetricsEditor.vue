<script setup lang="ts">
import { computed, ref, watch } from 'vue'
import { useI18n } from 'vue-i18n'
import { priorities, PriorityLabel } from '@/features/service-desk/request'
import { HttpError } from '@/shared/api/http'
import {
  cardClass,
  inputClass,
  primaryButtonClass,
  quietButtonClass,
  secondaryButtonClass,
} from '@/shared/ui/classes'
import QueryState from '@/shared/ui/QueryState.vue'
import { isValidHours } from './sla-goals-draft'
import { slaStarts, slaStops, useSaveSlaMetrics, useSlaMetrics } from './sla-metrics-api'
import {
  draftsFrom,
  MAX_SLA_METRICS,
  newMetricDraft,
  pausableStatuses,
  problemsOf,
  toMetricsInput,
  type SlaMetricDraft,
} from './sla-metrics-draft'

const props = defineProps<{ itServiceKey: string }>()

const { t } = useI18n()
const metrics = useSlaMetrics(() => props.itServiceKey)
const save = useSaveSlaMetrics(() => props.itServiceKey)

const drafts = ref<SlaMetricDraft[]>([])
const baseline = ref('')

watch(
  () => metrics.data.value,
  (current) => {
    if (current === undefined) return
    drafts.value = draftsFrom(current)
    baseline.value = JSON.stringify(toMetricsInput(drafts.value))
  },
  { immediate: true },
)

const dirty = computed(() => JSON.stringify(toMetricsInput(drafts.value)) !== baseline.value)
const problems = computed(() => problemsOf(drafts.value))
const canSave = computed(() => dirty.value && problems.value.length === 0 && !save.isPending.value)
const saveError = computed(() => {
  const error = save.error.value
  if (error === null) return null
  return error instanceof HttpError && error.detail !== undefined
    ? error.detail
    : t('common.saveFailed')
})

function add() {
  drafts.value.push(newMetricDraft())
}

function remove(index: number) {
  drafts.value.splice(index, 1)
}

function submit() {
  save.mutate(toMetricsInput(drafts.value))
}
</script>

<template>
  <QueryState :queries="[metrics]">
    <form class="max-w-3xl space-y-4" @submit.prevent="submit">
      <div>
        <h2 class="text-base font-semibold">{{ t('itServiceAdmin.slaMetrics.title') }}</h2>
        <p class="mt-1 text-sm text-slate-500 dark:text-slate-400">
          {{ t('itServiceAdmin.slaMetrics.lead') }}
        </p>
      </div>
      <p v-if="drafts.length === 0" class="text-sm text-slate-500 dark:text-slate-400">
        {{ t('itServiceAdmin.slaMetrics.empty') }}
      </p>
      <section
        v-for="(draft, index) in drafts"
        :key="draft.clientId"
        :class="[cardClass, 'space-y-4 p-5']"
        data-test="sla-metric"
      >
        <div class="flex flex-wrap items-end gap-3">
          <label class="min-w-48 flex-1 text-sm">
            <span class="block font-medium">{{ t('itServiceAdmin.slaMetrics.name') }}</span>
            <input v-model="draft.name" maxlength="50" :class="[inputClass, 'mt-1']" />
          </label>
          <button type="button" :class="quietButtonClass" @click="remove(index)">
            {{ t('itServiceAdmin.slaMetrics.remove') }}
          </button>
        </div>
        <div class="grid gap-3 sm:grid-cols-2">
          <label class="text-sm">
            <span class="block font-medium">{{ t('itServiceAdmin.slaMetrics.startsOn') }}</span>
            <select v-model="draft.startsOn" :class="[inputClass, 'mt-1']">
              <option v-for="start in slaStarts" :key="start" :value="start">
                {{ t(`itServiceAdmin.slaMetrics.starts.${start}`) }}
              </option>
            </select>
          </label>
          <label class="text-sm">
            <span class="block font-medium">{{ t('itServiceAdmin.slaMetrics.stopsOn') }}</span>
            <select v-model="draft.stopsOn" :class="[inputClass, 'mt-1']">
              <option v-for="stop in slaStops" :key="stop" :value="stop">
                {{ t(`itServiceAdmin.slaMetrics.stops.${stop}`) }}
              </option>
            </select>
          </label>
        </div>
        <fieldset class="text-sm">
          <legend class="font-medium">{{ t('itServiceAdmin.slaMetrics.pausedIn') }}</legend>
          <div class="mt-1 flex flex-wrap gap-x-4 gap-y-1">
            <label v-for="status in pausableStatuses" :key="status" class="flex items-center gap-2">
              <input
                v-model="draft.pausedIn"
                type="checkbox"
                :value="status"
                class="size-4 rounded border-slate-300 dark:border-slate-600"
              />
              {{ t(`request.category.${status}`) }}
            </label>
          </div>
        </fieldset>
        <fieldset class="text-sm">
          <legend class="font-medium">{{ t('itServiceAdmin.slaMetrics.goals') }}</legend>
          <div class="mt-1 grid gap-2 sm:grid-cols-5">
            <label v-for="priority in priorities" :key="priority" class="space-y-1">
              <PriorityLabel :priority="priority" />
              <input
                v-model="draft.hours[priority]"
                inputmode="decimal"
                :aria-label="
                  t('itServiceAdmin.slaMetrics.goalLabel', {
                    priority: t(`request.priority.${priority}`),
                    metric: draft.name,
                  })
                "
                :aria-invalid="!isValidHours(draft.hours[priority])"
                :class="inputClass"
              />
            </label>
          </div>
        </fieldset>
      </section>

      <button
        type="button"
        :class="secondaryButtonClass"
        :disabled="drafts.length >= MAX_SLA_METRICS"
        @click="add"
      >
        {{ t('itServiceAdmin.slaMetrics.add') }}
      </button>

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
          {{ t('itServiceAdmin.slaMetrics.saved') }}
        </span>
        <p
          v-for="problem in dirty ? problems : []"
          :key="problem"
          class="w-full text-sm text-red-600 dark:text-red-400"
        >
          {{ t(`itServiceAdmin.slaMetrics.problems.${problem}`) }}
        </p>
        <p v-if="saveError" role="alert" class="w-full text-sm text-red-600 dark:text-red-400">
          {{ saveError }}
        </p>
      </div>
    </form>
  </QueryState>
</template>
