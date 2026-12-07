<script setup lang="ts">
import { useI18n } from 'vue-i18n'
import { formatDateTime, isOpen, StatusBadge } from '@/features/service-desk/request'
import EmptyState from '@/shared/ui/EmptyState.vue'
import QueryState from '@/shared/ui/QueryState.vue'
import { cardClass } from '@/shared/ui/classes'
import { useMajorIncidents, type DeclaredIncident } from './api'
import AppPage from '@/shared/ui/AppPage.vue'

const { t } = useI18n()
const incidents = useMajorIncidents()

function state(incident: DeclaredIncident): 'active' | 'awaitingReview' | 'reviewed' {
  if (isOpen(incident.status.category)) return 'active'
  return incident.review === null ? 'awaitingReview' : 'reviewed'
}

const stateClass = {
  active: 'bg-red-100 text-red-800 dark:bg-red-500/15 dark:text-red-200',
  awaitingReview: 'bg-amber-100 text-amber-900 dark:bg-amber-500/15 dark:text-amber-200',
  reviewed: 'bg-emerald-100 text-emerald-800 dark:bg-emerald-500/15 dark:text-emerald-200',
}
</script>

<template>
  <AppPage :title="t('majorIncident.title')" :lead="t('majorIncident.lead')">
    <div class="mt-6 space-y-4">
      <QueryState :queries="[incidents]">
        <EmptyState
          v-if="incidents.data.value?.length === 0"
          class="mt-6"
          :message="t('majorIncident.empty')"
        />
        <ul v-else class="space-y-3">
          <li
            v-for="incident in incidents.data.value"
            :key="incident.key"
            :class="[cardClass, 'space-y-2 p-5']"
          >
            <div class="flex flex-wrap items-start justify-between gap-2">
              <RouterLink :to="`/queue/${incident.key}`" class="min-w-0 hover:underline">
                <span class="font-mono text-xs text-slate-500">{{ incident.key }}</span>
                <span class="block font-semibold break-words">{{ incident.summary }}</span>
              </RouterLink>
              <div class="flex shrink-0 items-center gap-2">
                <span
                  :class="[
                    'rounded-full px-2.5 py-0.5 text-xs font-medium',
                    stateClass[state(incident)],
                  ]"
                >
                  {{ t(`majorIncident.states.${state(incident)}`) }}
                </span>
                <StatusBadge :status="incident.status" />
              </div>
            </div>
            <p class="text-xs text-slate-500 dark:text-slate-400">
              {{
                t('majorIncident.declaredBy', {
                  name: incident.declaredBy,
                  at: formatDateTime(incident.declaredAt),
                })
              }}
              ·
              {{
                incident.assignee === null
                  ? t('majorIncident.unassigned')
                  : t('majorIncident.assignee', { name: incident.assignee })
              }}
            </p>
            <dl v-if="incident.review" class="grid gap-2 text-sm sm:grid-cols-2">
              <div>
                <dt class="text-xs font-medium text-slate-500">
                  {{ t('majorIncident.card.cause') }}
                </dt>
                <dd class="break-words whitespace-pre-line">{{ incident.review.cause }}</dd>
              </div>
              <div>
                <dt class="text-xs font-medium text-slate-500">
                  {{ t('majorIncident.card.actions') }}
                </dt>
                <dd class="break-words whitespace-pre-line">{{ incident.review.actions }}</dd>
              </div>
            </dl>
          </li>
        </ul>
      </QueryState>
    </div>
  </AppPage>
</template>
