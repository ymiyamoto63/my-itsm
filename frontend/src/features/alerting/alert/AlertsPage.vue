<script setup lang="ts">
import { computed, ref } from 'vue'
import { useI18n } from 'vue-i18n'
import { useCurrentUser } from '@/features/platform/auth'
import { canManage, useDepartments, useServiceChoice } from '@/features/platform/department'
import { useItServices } from '@/features/platform/it-service'
import { PriorityLabel, formatDateTime } from '@/features/service-desk/request'
import EmptyState from '@/shared/ui/EmptyState.vue'
import QueryState from '@/shared/ui/QueryState.vue'
import { cardClass, inputClass } from '@/shared/ui/classes'
import { alertStatuses, useAlerts, useOpenAlertCounts, type AlertStatus } from './api'
import EscalationEditor from './EscalationEditor.vue'
import IntegrationEditor from './IntegrationEditor.vue'
import AppPage from '@/shared/ui/AppPage.vue'

const { t } = useI18n()
const { data: user } = useCurrentUser()
const allServices = useItServices()
const serviceKeys = computed(() => (allServices.data.value ?? []).map((service) => service.key))
const openAlerts = useOpenAlertCounts(serviceKeys)
const { itServiceKey, itServices } = useServiceChoice('alerts', openAlerts)
const status = ref<AlertStatus>('OPEN')

const alerts = useAlerts(itServiceKey, status)
const departments = useDepartments()
const department = computed(() => {
  const departmentId = itServices.data.value?.find(
    (itService) => itService.key === itServiceKey.value,
  )?.departmentId
  return departments.data.value?.find((candidate) => candidate.id === departmentId)
})
const managesItService = computed(
  () =>
    itServices.data.value?.find((itService) => itService.key === itServiceKey.value)?.manageable ===
    true,
)
</script>

<template>
  <AppPage :title="t('alert.title')" :lead="t('alert.lead')"
    ><QueryState :queries="[itServices]">
      <div class="mt-6 max-w-xs space-y-1.5">
        <label for="alert-it-service" class="block text-sm font-medium">
          {{ t('alert.itService') }}
        </label>
        <select id="alert-it-service" v-model="itServiceKey" :class="inputClass">
          <option
            v-for="itService in itServices.data.value"
            :key="itService.key"
            :value="itService.key"
          >
            {{
              openAlerts(itService.key) > 0
                ? t('alert.serviceWithOpen', {
                    name: itService.name,
                    count: openAlerts(itService.key),
                  })
                : itService.name
            }}
          </option>
        </select>
      </div>

      <div
        role="group"
        :aria-label="t('alert.statuses')"
        class="mt-6 inline-flex rounded-lg border border-slate-200 p-0.5 dark:border-slate-700"
      >
        <button
          v-for="choice in alertStatuses"
          :key="choice"
          type="button"
          :aria-pressed="status === choice"
          :class="[
            'rounded-md px-3 py-1.5 text-sm font-medium transition',
            status === choice
              ? 'bg-brand-600 text-white'
              : 'text-slate-600 hover:bg-slate-100 dark:text-slate-300 dark:hover:bg-slate-800',
          ]"
          @click="status = choice"
        >
          {{ t(`alert.status.${choice}`) }}
        </button>
      </div>

      <QueryState :queries="[alerts]">
        <EmptyState
          v-if="alerts.data.value?.length === 0"
          class="mt-6"
          :message="t(`alert.none.${status}`)"
        />
        <ul v-else :aria-label="t(`alert.status.${status}`)" class="mt-4 space-y-2">
          <li v-for="alert in alerts.data.value" :key="alert.id">
            <RouterLink
              :to="{ name: 'alert', params: { id: alert.id } }"
              :class="[
                cardClass,
                'flex flex-wrap items-center justify-between gap-3 p-4 transition hover:border-brand-300 dark:hover:border-brand-500/50',
              ]"
            >
              <div class="min-w-0 space-y-1">
                <p class="flex flex-wrap items-center gap-2">
                  <PriorityLabel :priority="alert.priority" />
                  <span class="font-medium">{{ alert.summary }}</span>
                  <span
                    v-if="alert.occurrences > 1"
                    class="rounded-full bg-slate-100 px-2 py-0.5 text-xs font-semibold text-slate-700 dark:bg-slate-800 dark:text-slate-200"
                  >
                    {{ t('alert.occurrences', { count: alert.occurrences }) }}
                  </span>
                </p>
                <p class="text-xs text-slate-500 dark:text-slate-400">
                  {{ t('alert.lastOccurred', { time: formatDateTime(alert.lastOccurredAt) }) }}
                  ·
                  {{
                    alert.responder
                      ? t('alert.responder', { name: alert.responder.displayName })
                      : t('alert.noResponder')
                  }}
                  <template v-if="alert.request"> · {{ alert.request }}</template>
                </p>
              </div>
            </RouterLink>
          </li>
        </ul>
      </QueryState>

      <EscalationEditor
        v-if="department"
        :key="`escalation-${department.id}`"
        :department-id="department.id"
        :department-name="department.name"
        :editable="user !== null && user !== undefined && canManage(department, user)"
      />

      <IntegrationEditor
        v-if="managesItService"
        :key="itServiceKey"
        :it-service-key="itServiceKey"
      />
    </QueryState>
  </AppPage>
</template>
