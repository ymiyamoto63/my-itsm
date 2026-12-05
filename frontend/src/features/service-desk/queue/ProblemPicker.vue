<script setup lang="ts">
import { computed } from 'vue'
import { useI18n } from 'vue-i18n'
import { ProblemWorkaround } from '@/features/itsm/problem'
import { useChangeRequest, type ServiceRequest } from '@/features/service-desk/request'
import { cardClass, inputClass } from '@/shared/ui/classes'
import { useQueue } from './api'
import { emptyFilter } from './queue-filter'

const props = defineProps<{ request: ServiceRequest }>()

const { t } = useI18n()
const change = useChangeRequest(() => props.request.key)
const problems = useQueue(() => ({
  ...emptyFilter(),
  supportDesks: [props.request.supportDeskKey],
  workCategories: ['PROBLEM'],
  statuses: ['WAITING_FOR_SUPPORT', 'IN_PROGRESS', 'WAITING_FOR_CUSTOMER', 'RESOLVED'],
}))

const options = computed(() => {
  const listed = (problems.data.value ?? []).map((problem) => ({
    key: problem.key,
    label: `${problem.key} ${problem.summary}`,
  }))
  const current = props.request.problem
  return current === null || listed.some((option) => option.key === current)
    ? listed
    : [{ key: current, label: current }, ...listed]
})

function onChange(event: Event) {
  const value = (event.target as HTMLSelectElement).value
  change.mutate({ kind: 'problem', problem: value === '' ? null : value })
}
</script>

<template>
  <section :class="[cardClass, 'space-y-3 p-5']">
    <div>
      <label for="problem" class="text-sm font-semibold">{{ t('queue.problem.title') }}</label>
      <p class="mt-1 text-xs text-slate-500 dark:text-slate-400">{{ t('queue.problem.lead') }}</p>
    </div>
    <select
      id="problem"
      :value="request.problem ?? ''"
      :disabled="change.isPending.value"
      :class="inputClass"
      @change="onChange"
    >
      <option value="">{{ t('queue.problem.none') }}</option>
      <option v-for="option in options" :key="option.key" :value="option.key">
        {{ option.label }}
      </option>
    </select>
    <ProblemWorkaround v-if="request.problem !== null" :problem-key="request.problem" />
    <RouterLink
      v-if="request.problem !== null"
      :to="`/queue/${request.problem}`"
      class="inline-block text-sm font-medium text-brand-600 hover:underline"
    >
      {{ t('queue.problem.open', { key: request.problem }) }}
    </RouterLink>
    <p v-if="change.error.value" role="alert" class="text-sm text-red-600">
      {{ t('queue.changeFailed') }}
    </p>
  </section>
</template>
