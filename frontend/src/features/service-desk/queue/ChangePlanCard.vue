<script setup lang="ts">
import { computed, ref, watch } from 'vue'
import { useI18n } from 'vue-i18n'
import {
  changeRisks,
  formatDateTime,
  StatusBadge,
  useChangeRequest,
  useChangeSchedule,
  type ChangeRisk,
  type ServiceRequest,
} from '@/features/service-desk/request'
import { cardClass, inputClass, primaryButtonClass } from '@/shared/ui/classes'
import { freezesOverlapping, useChangeFreezes } from '@/features/itsm/change'
import { ChangeMaintenanceWindows } from '@/features/itsm/maintenance-window'
import { fromLocalInput, LONGEST_CHANGE_DAYS, toLocalInput, windowProblem } from './change-window'

const props = defineProps<{ request: ServiceRequest }>()

const { t } = useI18n()
const change = useChangeRequest(() => props.request)

const risk = ref<ChangeRisk>('MEDIUM')
const start = ref('')
const end = ref('')

watch(
  () => props.request.changePlan,
  (plan) => {
    risk.value = plan?.risk ?? 'MEDIUM'
    start.value = plan === null ? '' : toLocalInput(plan.start)
    end.value = plan === null ? '' : toLocalInput(plan.end)
  },
  { immediate: true },
)

const problem = computed(() =>
  windowProblem(fromLocalInput(start.value), fromLocalInput(end.value)),
)

const planned = computed(() => {
  const plan = props.request.changePlan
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
  (schedule.data.value ?? []).filter((item) => item.request.key !== props.request.key),
)

function save() {
  const from = fromLocalInput(start.value)
  const to = fromLocalInput(end.value)
  if (from === null || to === null || problem.value !== null) return
  change.mutate({ kind: 'changePlan', plan: { risk: risk.value, start: from, end: to } })
}
</script>

<template>
  <section :class="[cardClass, 'space-y-3 p-5']" :aria-label="t('queue.changePlan.title')">
    <div>
      <h2 class="text-sm font-semibold">{{ t('queue.changePlan.title') }}</h2>
      <p class="mt-1 text-xs text-muted">
        {{ t('queue.changePlan.lead', { days: LONGEST_CHANGE_DAYS }) }}
      </p>
    </div>
    <form class="space-y-3" @submit.prevent="save">
      <div class="space-y-1.5">
        <label for="change-risk" class="block text-xs font-medium">
          {{ t('queue.changePlan.risk') }}
        </label>
        <select id="change-risk" v-model="risk" :class="inputClass">
          <option v-for="option in changeRisks" :key="option" :value="option">
            {{ t(`request.risk.${option}`) }}
          </option>
        </select>
      </div>
      <div class="space-y-1.5">
        <label for="change-start" class="block text-xs font-medium">
          {{ t('queue.changePlan.start') }}
        </label>
        <input id="change-start" v-model="start" type="datetime-local" :class="inputClass" />
      </div>
      <div class="space-y-1.5">
        <label for="change-end" class="block text-xs font-medium">
          {{ t('queue.changePlan.end') }}
        </label>
        <input id="change-end" v-model="end" type="datetime-local" :class="inputClass" />
      </div>
      <p v-if="problem !== null && problem !== 'missing'" class="text-xs text-danger" role="alert">
        {{ t(`queue.changePlan.problems.${problem}`, { days: LONGEST_CHANGE_DAYS }) }}
      </p>
      <button
        type="submit"
        :disabled="problem !== null || change.isPending.value"
        :class="primaryButtonClass"
      >
        {{ t('queue.changePlan.save') }}
      </button>
      <p v-if="change.isSuccess.value" role="status" class="text-xs text-success">
        {{ t('queue.changePlan.saved') }}
      </p>
      <p v-if="change.error.value" role="alert" class="text-sm text-danger">
        {{ t('queue.changeFailed') }}
      </p>
    </form>
    <ChangeMaintenanceWindows
      :request-key="request.key"
      :plan="
        request.changePlan === null
          ? null
          : { start: request.changePlan.start, end: request.changePlan.end }
      "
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
        {{ t('queue.changePlan.overlaps', { count: overlapping.length }) }}
      </p>
      <ul class="space-y-1">
        <li v-for="item in overlapping" :key="item.request.key" class="flex items-center gap-2">
          <RouterLink
            :to="`/queue/${item.request.key}`"
            class="min-w-0 truncate text-sm hover:underline"
          >
            <span class="font-mono text-xs text-muted">{{ item.request.key }}</span>
            {{ item.request.summary }}
          </RouterLink>
          <StatusBadge :status="item.request.status" />
        </li>
      </ul>
      <p class="text-xs text-warning-strong">
        {{
          t('queue.changePlan.overlapHint', {
            from: formatDateTime(planned.from),
            to: formatDateTime(planned.to),
          })
        }}
      </p>
    </div>
  </section>
</template>
