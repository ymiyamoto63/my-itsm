<script setup lang="ts">
import { computed } from 'vue'
import { useI18n } from 'vue-i18n'
import type { ServiceRequest } from '@/features/service-desk/request'
import QueryState from '@/shared/ui/QueryState.vue'
import { cardClass } from '@/shared/ui/classes'
import { levels, priorityOf, useAssess, useAssessment, type Level } from './api'

const props = defineProps<{ request: ServiceRequest }>()

const { t } = useI18n()
const assessment = useAssessment(() => props.request.key)
const assess = useAssess(() => props.request.key)

const chosen = computed(() => {
  const value = assessment.data.value
  return value?.impact && value.urgency ? { impact: value.impact, urgency: value.urgency } : null
})

function levelText(level: Level) {
  return t(`triage.level.${level}`)
}

function priorityText(impact: Level, urgency: Level) {
  return t(`request.priority.${priorityOf(impact, urgency)}`)
}

function isChosen(impact: Level, urgency: Level) {
  return chosen.value?.impact === impact && chosen.value.urgency === urgency
}

function choose(impact: Level, urgency: Level) {
  if (isChosen(impact, urgency)) return
  assess.mutate({ impact, urgency })
}
</script>

<template>
  <section :class="[cardClass, 'p-4']" :aria-labelledby="`triage-${request.key}`">
    <div class="flex items-baseline justify-between gap-2">
      <h2 :id="`triage-${request.key}`" class="text-sm font-semibold">{{ t('triage.title') }}</h2>
      <span v-if="assess.isPending.value" class="text-xs text-slate-500 dark:text-slate-400">
        {{ t('triage.saving') }}
      </span>
    </div>
    <p class="mt-1 text-xs text-slate-500 dark:text-slate-400">{{ t('triage.hint') }}</p>
    <QueryState :queries="[assessment]">
      <table class="mt-3 w-full table-fixed border-separate border-spacing-1 text-xs">
        <thead>
          <tr>
            <th scope="col" class="text-left font-medium text-slate-500 dark:text-slate-400">
              <span class="sr-only">{{ t('triage.impact') }} / {{ t('triage.urgency') }}</span>
            </th>
            <th
              v-for="urgency in levels"
              :key="urgency"
              scope="col"
              class="font-medium text-slate-500 dark:text-slate-400"
            >
              {{ t('triage.urgency') }} {{ levelText(urgency) }}
            </th>
          </tr>
        </thead>
        <tbody>
          <tr v-for="impact in levels" :key="impact">
            <th
              scope="row"
              class="text-left font-medium whitespace-nowrap text-slate-500 dark:text-slate-400"
            >
              {{ t('triage.impact') }} {{ levelText(impact) }}
            </th>
            <td v-for="urgency in levels" :key="urgency">
              <button
                type="button"
                class="w-full rounded-md border px-1 py-1.5 transition disabled:opacity-50"
                :class="
                  isChosen(impact, urgency)
                    ? 'border-brand-600 bg-brand-600 font-semibold text-white'
                    : 'border-slate-200 hover:bg-slate-50 dark:border-slate-700 dark:hover:bg-slate-800'
                "
                :aria-pressed="isChosen(impact, urgency)"
                :aria-label="
                  t('triage.cell', {
                    impact: levelText(impact),
                    urgency: levelText(urgency),
                    priority: priorityText(impact, urgency),
                  })
                "
                :disabled="assess.isPending.value"
                @click="choose(impact, urgency)"
              >
                {{ priorityText(impact, urgency) }}
              </button>
            </td>
          </tr>
        </tbody>
      </table>
      <p class="mt-2 text-xs text-slate-600 dark:text-slate-300">
        <template v-if="chosen">
          {{
            t('triage.current', {
              impact: levelText(chosen.impact),
              urgency: levelText(chosen.urgency),
              priority: priorityText(chosen.impact, chosen.urgency),
            })
          }}
        </template>
        <template v-else>{{ t('triage.unset') }}</template>
      </p>
      <p
        v-if="chosen && priorityOf(chosen.impact, chosen.urgency) !== request.priority"
        class="mt-1 text-xs text-amber-700 dark:text-amber-400"
      >
        {{ t('triage.differs') }}
      </p>
      <p v-if="assess.isError.value" role="alert" class="mt-2 text-xs text-red-600">
        {{ t('triage.failed') }}
      </p>
    </QueryState>
  </section>
</template>
