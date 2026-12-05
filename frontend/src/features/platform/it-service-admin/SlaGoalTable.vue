<script setup lang="ts">
import { computed } from 'vue'
import { useI18n } from 'vue-i18n'
import { PriorityLabel, priorities, type Priority } from '@/features/service-desk/request'
import { inputClass } from '@/shared/ui/classes'
import type { SlaMetric } from './sla-metrics-api'
import { hoursOf, isValidHours, type GoalsDraft, type HoursByPriority } from './sla-goals-draft'

const props = defineProps<{ metrics: readonly SlaMetric[] }>()
const draft = defineModel<GoalsDraft>({ required: true })

const { t } = useI18n()

const columns = computed(() =>
  props.metrics.flatMap((metric) => {
    const hours: HoursByPriority | undefined = draft.value[metric.id ?? '']
    return hours === undefined ? [] : [{ metric, hours }]
  }),
)

function placeholder(metric: SlaMetric, priority: Priority): string {
  return hoursOf(metric.goals.find((goal) => goal.priority === priority)?.targetMinutes)
}
</script>

<template>
  <table class="w-full text-left text-sm">
    <thead class="text-xs text-slate-500 dark:text-slate-400">
      <tr>
        <th scope="col" class="py-2 pr-4 font-medium">{{ t('itServiceAdmin.sla.priority') }}</th>
        <th
          v-for="column in columns"
          :key="column.metric.name"
          scope="col"
          class="py-2 pr-4 font-medium"
        >
          {{ column.metric.name }}
        </th>
      </tr>
    </thead>
    <tbody class="divide-y divide-slate-100 dark:divide-slate-800">
      <tr v-for="priority in priorities" :key="priority" data-test="sla-goal-row">
        <th scope="row" class="py-2 pr-4 font-normal">
          <PriorityLabel :priority="priority" />
        </th>
        <td v-for="column in columns" :key="column.metric.name" class="py-2 pr-4">
          <div class="w-24">
            <input
              v-model="column.hours[priority]"
              inputmode="decimal"
              :aria-label="
                t('itServiceAdmin.sla.goalLabel', {
                  metric: column.metric.name,
                  priority: t(`request.priority.${priority}`),
                })
              "
              :aria-invalid="!isValidHours(column.hours[priority])"
              :placeholder="placeholder(column.metric, priority)"
              :class="inputClass"
            />
          </div>
        </td>
      </tr>
    </tbody>
  </table>
</template>
