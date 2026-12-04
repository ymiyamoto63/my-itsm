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
import { fromLocalInput, LONGEST_CHANGE_DAYS, toLocalInput, windowProblem } from './change-window'

const props = defineProps<{ request: ServiceRequest }>()

const { t } = useI18n()
const change = useChangeRequest(() => props.request.key)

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
      <p class="mt-1 text-xs text-slate-500 dark:text-slate-400">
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
      <p v-if="problem !== null && problem !== 'missing'" class="text-xs text-red-600" role="alert">
        {{ t(`queue.changePlan.problems.${problem}`, { days: LONGEST_CHANGE_DAYS }) }}
      </p>
      <button
        type="submit"
        :disabled="problem !== null || change.isPending.value"
        :class="primaryButtonClass"
      >
        {{ t('queue.changePlan.save') }}
      </button>
      <p v-if="change.isSuccess.value" role="status" class="text-xs text-emerald-700">
        {{ t('queue.changePlan.saved') }}
      </p>
      <p v-if="change.error.value" role="alert" class="text-sm text-red-600">
        {{ t('queue.changeFailed') }}
      </p>
    </form>
    <div
      v-if="planned !== null && overlapping.length > 0"
      class="space-y-2 rounded-lg bg-amber-50 p-3 dark:bg-amber-500/10"
    >
      <p class="text-xs font-medium text-amber-800 dark:text-amber-200">
        {{ t('queue.changePlan.overlaps', { count: overlapping.length }) }}
      </p>
      <ul class="space-y-1">
        <li v-for="item in overlapping" :key="item.request.key" class="flex items-center gap-2">
          <RouterLink
            :to="`/queue/${item.request.key}`"
            class="min-w-0 truncate text-sm hover:underline"
          >
            <span class="font-mono text-xs text-slate-500">{{ item.request.key }}</span>
            {{ item.request.summary }}
          </RouterLink>
          <StatusBadge :status="item.request.status" />
        </li>
      </ul>
      <p class="text-xs text-amber-800 dark:text-amber-200">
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
