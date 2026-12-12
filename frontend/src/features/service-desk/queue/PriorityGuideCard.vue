<script setup lang="ts">
import { useI18n } from 'vue-i18n'
import {
  priorities,
  useChangeRequest,
  type Priority,
  type ServiceRequest,
} from '@/features/service-desk/request'
import SideCard from '@/shared/ui/SideCard.vue'

const props = defineProps<{ request: ServiceRequest }>()

const { t } = useI18n()
const change = useChangeRequest(() => props.request)

const levels = ['HIGH', 'MEDIUM', 'LOW'] as const
type Level = (typeof levels)[number]
const weights: Record<Level, number> = { HIGH: 2, MEDIUM: 1, LOW: 0 }

function priorityOf(impact: Level, urgency: Level): Priority {
  return priorities[4 - weights[impact] - weights[urgency]] ?? 'LOWEST'
}

function levelText(level: Level) {
  return t(`queue.priorityGuide.level.${level}`)
}

function priorityText(priority: Priority) {
  return t(`request.priority.${priority}`)
}

function choose(impact: Level, urgency: Level) {
  const priority = priorityOf(impact, urgency)
  if (priority === props.request.priority) return
  change.mutate({ kind: 'priority', priority })
}
</script>

<template>
  <SideCard
    :title="t('queue.priorityGuide.title')"
    :lead="t('queue.priorityGuide.hint')"
    fold-id="priority-guide"
    :summary="priorityText(request.priority)"
  >
    <template #actions>
      <span v-if="change.isPending.value" class="text-xs text-muted">
        {{ t('queue.priorityGuide.saving') }}
      </span>
    </template>
    <table class="w-full table-fixed border-separate border-spacing-1 text-xs">
      <thead>
        <tr>
          <th scope="col" class="text-left font-medium text-muted">
            <span class="sr-only">
              {{ t('queue.priorityGuide.impact') }} / {{ t('queue.priorityGuide.urgency') }}
            </span>
          </th>
          <th v-for="urgency in levels" :key="urgency" scope="col" class="font-medium text-muted">
            {{ t('queue.priorityGuide.urgency') }} {{ levelText(urgency) }}
          </th>
        </tr>
      </thead>
      <tbody>
        <tr v-for="impact in levels" :key="impact">
          <th scope="row" class="text-left font-medium whitespace-nowrap text-muted">
            {{ t('queue.priorityGuide.impact') }} {{ levelText(impact) }}
          </th>
          <td v-for="urgency in levels" :key="urgency">
            <button
              type="button"
              class="w-full rounded-md border px-1 py-1.5 transition disabled:opacity-50"
              :class="
                priorityOf(impact, urgency) === request.priority
                  ? 'border-primary bg-primary-solid font-semibold text-on-accent'
                  : 'border-line hover:bg-sunken'
              "
              :aria-pressed="priorityOf(impact, urgency) === request.priority"
              :aria-label="
                t('queue.priorityGuide.cell', {
                  impact: levelText(impact),
                  urgency: levelText(urgency),
                  priority: priorityText(priorityOf(impact, urgency)),
                })
              "
              :disabled="change.isPending.value"
              @click="choose(impact, urgency)"
            >
              {{ priorityText(priorityOf(impact, urgency)) }}
            </button>
          </td>
        </tr>
      </tbody>
    </table>
    <p v-if="change.isError.value" role="alert" class="mt-2 text-xs text-danger">
      {{ t('queue.priorityGuide.failed') }}
    </p>
  </SideCard>
</template>
