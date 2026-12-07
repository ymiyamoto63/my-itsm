<script setup lang="ts">
import { computed } from 'vue'
import { useI18n } from 'vue-i18n'
import type { ServiceRequest } from '@/features/service-desk/request'
import QueryState from '@/shared/ui/QueryState.vue'
import SideCard from '@/shared/ui/SideCard.vue'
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
  <SideCard
    :title="t('triage.title')"
    :lead="t('triage.hint')"
    fold-id="assessment"
    :summary="
      chosen
        ? t('triage.short', {
            impact: levelText(chosen.impact),
            urgency: levelText(chosen.urgency),
          })
        : t('triage.unsetShort')
    "
  >
    <template #actions>
      <span v-if="assess.isPending.value" class="text-xs text-muted">
        {{ t('triage.saving') }}
      </span>
    </template>
    <QueryState :queries="[assessment]">
      <table class="w-full table-fixed border-separate border-spacing-1 text-xs">
        <thead>
          <tr>
            <th scope="col" class="text-left font-medium text-muted">
              <span class="sr-only">{{ t('triage.impact') }} / {{ t('triage.urgency') }}</span>
            </th>
            <th v-for="urgency in levels" :key="urgency" scope="col" class="font-medium text-muted">
              {{ t('triage.urgency') }} {{ levelText(urgency) }}
            </th>
          </tr>
        </thead>
        <tbody>
          <tr v-for="impact in levels" :key="impact">
            <th scope="row" class="text-left font-medium whitespace-nowrap text-muted">
              {{ t('triage.impact') }} {{ levelText(impact) }}
            </th>
            <td v-for="urgency in levels" :key="urgency">
              <button
                type="button"
                class="w-full rounded-md border px-1 py-1.5 transition disabled:opacity-50"
                :class="
                  isChosen(impact, urgency)
                    ? 'border-primary bg-primary-solid font-semibold text-on-accent'
                    : 'border-line hover:bg-sunken'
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
      <p class="mt-2 text-xs text-secondary">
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
        class="mt-1 text-xs text-warning"
      >
        {{ t('triage.differs') }}
      </p>
      <p v-if="assess.isError.value" role="alert" class="mt-2 text-xs text-danger">
        {{ t('triage.failed') }}
      </p>
    </QueryState>
  </SideCard>
</template>
