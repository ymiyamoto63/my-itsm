<script setup lang="ts">
import { computed, ref, watch } from 'vue'
import { useI18n } from 'vue-i18n'
import {
  changeRisks,
  formatDateTime,
  StatusBadge,
  type ChangeRisk,
} from '@/features/service-desk/request'
import { ChangeMaintenanceWindows } from '@/features/itsm/maintenance-window'
import { cardClass, inputClass, primaryButtonClass } from '@/shared/ui/classes'
import {
  changeResults,
  freezesOverlapping,
  TEXT_LIMIT,
  useChangeFreezes,
  useChangeRecord,
  useChangeSchedule,
  useSaveChangeRecord,
  useSaveChangeReview,
  type ChangePlan,
  type ChangeResult,
  type ChangeType,
} from './api'
import { fromLocalInput, LONGEST_CHANGE_DAYS, toLocalInput, windowProblem } from './change-window'

const props = defineProps<{ changeKey: string; resolved: boolean }>()

const { t } = useI18n()
const record = useChangeRecord(() => props.changeKey)
const save = useSaveChangeRecord(() => props.changeKey)
const saveReview = useSaveChangeReview(() => props.changeKey)
const type = ref<ChangeType>('NORMAL')
const risk = ref<ChangeRisk>('MEDIUM')
const start = ref('')
const end = ref('')
const rollbackPlan = ref('')
const result = ref<ChangeResult>('SUCCESS')
const notes = ref('')
const choosableTypes: ChangeType[] = ['NORMAL', 'EMERGENCY']

watch(
  () => record.data.value,
  (saved) => {
    type.value = saved?.type ?? 'NORMAL'
    risk.value = saved?.plan?.risk ?? 'MEDIUM'
    start.value = saved?.plan ? toLocalInput(saved.plan.start) : ''
    end.value = saved?.plan ? toLocalInput(saved.plan.end) : ''
    rollbackPlan.value = saved?.rollbackPlan ?? ''
    result.value = saved?.review?.result ?? 'SUCCESS'
    notes.value = saved?.review?.notes ?? ''
  },
  { immediate: true },
)

const standard = computed(() => record.data.value?.type === 'STANDARD')

const unplanned = computed(() => start.value === '' && end.value === '')
const problem = computed(() =>
  unplanned.value ? null : windowProblem(fromLocalInput(start.value), fromLocalInput(end.value)),
)

const planned = computed(() => {
  const plan = record.data.value?.plan ?? null
  return plan === null ? null : { from: plan.start, to: plan.end }
})
const schedule = useChangeSchedule(planned)
const freezes = useChangeFreezes(planned)
const frozenBy = computed(() => {
  const plan = planned.value
  if (plan === null) return ''
  return freezesOverlapping(freezes.data.value ?? [], plan.from, plan.to)
    .map((freeze) => freeze.name)
    .join('、')
})
const overlapping = computed(() =>
  (schedule.data.value ?? []).filter((item) => item.key !== props.changeKey),
)

const notesNeeded = computed(() => result.value !== 'SUCCESS' && notes.value.trim() === '')

function planToSave(): ChangePlan | null {
  const from = fromLocalInput(start.value)
  const to = fromLocalInput(end.value)
  return from === null || to === null ? null : { risk: risk.value, start: from, end: to }
}

function submit() {
  if (save.isPending.value || problem.value !== null) return
  save.mutate({ type: type.value, plan: planToSave(), rollbackPlan: rollbackPlan.value.trim() })
}

function submitReview() {
  if (notesNeeded.value || saveReview.isPending.value) return
  saveReview.mutate({ result: result.value, notes: notes.value.trim() })
}
</script>

<template>
  <section
    v-if="record.data.value"
    :class="[cardClass, 'space-y-3 p-5']"
    :aria-label="t('change.record.title')"
  >
    <div>
      <h2 class="text-sm font-semibold">{{ t('change.record.title') }}</h2>
      <p class="mt-1 text-xs text-muted">
        {{ t('change.record.lead', { days: LONGEST_CHANGE_DAYS }) }}
      </p>
    </div>
    <form class="space-y-3" @submit.prevent="submit">
      <div class="space-y-1">
        <p v-if="standard" class="block text-xs font-medium">{{ t('change.record.type') }}</p>
        <label v-else for="change-type" class="block text-xs font-medium">
          {{ t('change.record.type') }}
        </label>
        <p v-if="standard" class="text-sm">
          {{ t('change.record.types.STANDARD') }}
          <span class="block text-xs text-muted">
            {{ t('change.record.standardNote') }}
          </span>
        </p>
        <select v-else id="change-type" v-model="type" :class="inputClass">
          <option v-for="choice in choosableTypes" :key="choice" :value="choice">
            {{ t(`change.record.types.${choice}`) }}
          </option>
        </select>
      </div>
      <div class="space-y-1">
        <label for="change-risk" class="block text-xs font-medium">
          {{ t('change.record.risk') }}
        </label>
        <select id="change-risk" v-model="risk" :class="inputClass">
          <option v-for="option in changeRisks" :key="option" :value="option">
            {{ t(`request.risk.${option}`) }}
          </option>
        </select>
      </div>
      <div class="grid gap-3 sm:grid-cols-2">
        <div class="space-y-1">
          <label for="change-start" class="block text-xs font-medium">
            {{ t('change.record.start') }}
          </label>
          <input id="change-start" v-model="start" type="datetime-local" :class="inputClass" />
        </div>
        <div class="space-y-1">
          <label for="change-end" class="block text-xs font-medium">
            {{ t('change.record.end') }}
          </label>
          <input id="change-end" v-model="end" type="datetime-local" :class="inputClass" />
        </div>
      </div>
      <p v-if="problem !== null" class="text-xs text-danger" role="alert">
        {{ t(`change.record.problems.${problem}`, { days: LONGEST_CHANGE_DAYS }) }}
      </p>
      <div class="space-y-1">
        <label for="change-rollback-plan" class="block text-xs font-medium">
          {{ t('change.record.rollbackPlan') }}
        </label>
        <textarea
          id="change-rollback-plan"
          v-model="rollbackPlan"
          rows="3"
          :maxlength="TEXT_LIMIT"
          :class="inputClass"
        />
      </div>
      <button
        type="submit"
        :class="primaryButtonClass"
        :disabled="problem !== null || save.isPending.value"
      >
        {{ save.isPending.value ? t('change.record.saving') : t('change.record.save') }}
      </button>
      <p v-if="save.isSuccess.value" role="status" class="text-xs text-muted">
        {{ t('change.record.saved') }}
      </p>
      <p v-if="save.isError.value" role="alert" class="text-sm text-danger">
        {{ t('change.record.failed') }}
      </p>
    </form>
    <ChangeMaintenanceWindows
      :request-key="changeKey"
      :plan="planned === null ? null : { start: planned.from, end: planned.to }"
    />
    <p
      v-if="frozenBy !== ''"
      role="status"
      class="rounded-lg bg-danger-soft p-3 text-xs font-medium text-danger"
    >
      ⚠ {{ t('change.freeze.overlaps', { names: frozenBy }) }}
    </p>
    <div
      v-if="planned !== null && overlapping.length > 0"
      class="space-y-2 rounded-lg bg-warning-soft p-3"
    >
      <p class="text-xs font-medium text-warning-strong">
        {{ t('change.record.overlaps', { count: overlapping.length }) }}
      </p>
      <ul class="space-y-1">
        <li v-for="item in overlapping" :key="item.key" class="flex items-center gap-2">
          <RouterLink :to="`/queue/${item.key}`" class="min-w-0 truncate text-sm hover:underline">
            <span class="font-mono text-xs text-muted">{{ item.key }}</span>
            {{ item.summary }}
          </RouterLink>
          <StatusBadge :status="item.status" />
        </li>
      </ul>
      <p class="text-xs text-warning-strong">
        {{
          t('change.record.overlapHint', {
            from: formatDateTime(planned.from),
            to: formatDateTime(planned.to),
          })
        }}
      </p>
    </div>
    <div class="space-y-3 border-t border-line pt-3">
      <div>
        <h3 class="text-sm font-semibold">{{ t('change.review.title') }}</h3>
        <p class="mt-1 text-xs text-muted">
          {{ resolved ? t('change.review.lead') : t('change.review.notYet') }}
        </p>
      </div>
      <form v-if="resolved" class="space-y-3" @submit.prevent="submitReview">
        <div class="space-y-1">
          <label for="change-result" class="block text-xs font-medium">
            {{ t('change.review.result') }}
          </label>
          <select id="change-result" v-model="result" :class="inputClass">
            <option v-for="choice in changeResults" :key="choice" :value="choice">
              {{ t(`change.review.results.${choice}`) }}
            </option>
          </select>
        </div>
        <div class="space-y-1">
          <label for="change-review-notes" class="block text-xs font-medium">
            {{ t('change.review.notes') }}
          </label>
          <textarea
            id="change-review-notes"
            v-model="notes"
            rows="3"
            :maxlength="TEXT_LIMIT"
            :class="inputClass"
          />
        </div>
        <p v-if="notesNeeded" class="text-xs text-warning">
          {{ t('change.review.notesNeeded') }}
        </p>
        <button
          type="submit"
          :class="primaryButtonClass"
          :disabled="notesNeeded || saveReview.isPending.value"
        >
          {{ saveReview.isPending.value ? t('change.record.saving') : t('change.review.save') }}
        </button>
        <p v-if="saveReview.isSuccess.value" role="status" class="text-xs text-muted">
          {{ t('change.record.saved') }}
        </p>
        <p v-if="saveReview.isError.value" role="alert" class="text-sm text-danger">
          {{ t('change.record.failed') }}
        </p>
      </form>
    </div>
  </section>
</template>
