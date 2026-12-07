<script setup lang="ts">
import { computed, ref } from 'vue'
import { useI18n } from 'vue-i18n'
import { useRequestTypes } from '@/features/platform/it-service'
import { PriorityLabel, formatDateTime } from '@/features/service-desk/request'
import QueryState from '@/shared/ui/QueryState.vue'
import {
  cardClass,
  inputClass,
  primaryButtonClass,
  secondaryButtonClass,
} from '@/shared/ui/classes'
import { useAlert, useAlertAction, type AlertAction } from './api'

const props = defineProps<{ id: string }>()

const { t } = useI18n()
const alert = useAlert(() => props.id)
const action = useAlertAction(() => props.id)
const itService = computed(() => alert.data.value?.itService ?? '')
const requestTypes = useRequestTypes(itService)
const requestTypeId = ref('')

function run(chosen: AlertAction) {
  action.mutate(chosen)
}
</script>

<template>
  <section class="mx-auto max-w-3xl px-6 py-8">
    <RouterLink
      :to="{ name: 'alerts' }"
      class="text-sm text-brand-700 hover:underline dark:text-brand-300"
    >
      ← {{ t('alert.back') }}
    </RouterLink>
    <QueryState :queries="[alert]" :not-found="t('alert.notFound')">
      <article v-if="alert.data.value" class="mt-4 space-y-6">
        <header class="space-y-2">
          <p class="flex flex-wrap items-center gap-2 text-sm">
            <PriorityLabel :priority="alert.data.value.priority" />
            <span
              class="rounded-full bg-slate-100 px-2 py-0.5 text-xs font-semibold text-slate-700 dark:bg-slate-800 dark:text-slate-200"
            >
              {{ t(`alert.status.${alert.data.value.status}`) }}
            </span>
            <span class="text-slate-500 dark:text-slate-400">
              {{ t('alert.occurrences', { count: alert.data.value.occurrences }) }}
            </span>
            <span
              v-if="alert.data.value.escalations > 0"
              class="rounded-full bg-amber-100 px-2 py-0.5 text-xs font-semibold text-amber-800 dark:bg-amber-500/15 dark:text-amber-200"
            >
              {{ t('alert.escalations', { count: alert.data.value.escalations }) }}
            </span>
          </p>
          <h1 class="text-xl font-semibold break-words">{{ alert.data.value.summary }}</h1>
        </header>

        <p
          v-if="alert.data.value.details !== ''"
          :class="[cardClass, 'p-4 text-sm whitespace-pre-wrap']"
        >
          {{ alert.data.value.details }}
        </p>

        <dl class="grid gap-x-6 gap-y-3 text-sm sm:grid-cols-[auto_1fr]">
          <template v-if="alert.data.value.key">
            <dt class="text-slate-500 dark:text-slate-400">{{ t('alert.key') }}</dt>
            <dd class="font-mono break-all">{{ alert.data.value.key }}</dd>
          </template>
          <dt class="text-slate-500 dark:text-slate-400">{{ t('alert.firstOccurred') }}</dt>
          <dd>{{ formatDateTime(alert.data.value.createdAt) }}</dd>
          <dt class="text-slate-500 dark:text-slate-400">{{ t('alert.responderLabel') }}</dt>
          <dd>{{ alert.data.value.responder?.displayName ?? t('alert.noResponder') }}</dd>
          <template v-if="alert.data.value.request">
            <dt class="text-slate-500 dark:text-slate-400">{{ t('alert.request') }}</dt>
            <dd>
              <RouterLink
                :to="{ name: 'queue-request', params: { requestKey: alert.data.value.request } }"
                class="font-medium text-brand-700 hover:underline dark:text-brand-300"
              >
                {{ alert.data.value.request }}
              </RouterLink>
            </dd>
          </template>
        </dl>

        <ul class="space-y-1 text-sm text-slate-500 dark:text-slate-400">
          <li v-if="alert.data.value.acknowledgedBy && alert.data.value.acknowledgedAt">
            {{
              t('alert.acknowledgedBy', {
                name: alert.data.value.acknowledgedBy.displayName,
                time: formatDateTime(alert.data.value.acknowledgedAt),
              })
            }}
          </li>
          <li v-if="alert.data.value.closedAt">
            {{
              alert.data.value.closedBy
                ? t('alert.closedBy', {
                    name: alert.data.value.closedBy.displayName,
                    time: formatDateTime(alert.data.value.closedAt),
                  })
                : t('alert.closedBySource', { time: formatDateTime(alert.data.value.closedAt) })
            }}
          </li>
        </ul>

        <div class="flex flex-wrap gap-2">
          <button
            v-if="alert.data.value.status === 'OPEN'"
            type="button"
            :class="primaryButtonClass"
            :disabled="action.isPending.value"
            @click="run({ kind: 'acknowledge' })"
          >
            {{ t('alert.acknowledge') }}
          </button>
          <button
            v-if="alert.data.value.status !== 'CLOSED'"
            type="button"
            :class="secondaryButtonClass"
            :disabled="action.isPending.value"
            @click="run({ kind: 'close' })"
          >
            {{ t('alert.close') }}
          </button>
        </div>

        <form
          v-if="alert.data.value.request === null"
          :class="[cardClass, 'grid gap-3 p-4 sm:grid-cols-[1fr_auto] sm:items-end']"
          @submit.prevent="run({ kind: 'request', requestTypeId })"
        >
          <div class="space-y-1.5">
            <label for="alert-request-type" class="block text-sm font-medium">
              {{ t('alert.requestType') }}
            </label>
            <select id="alert-request-type" v-model="requestTypeId" :class="inputClass">
              <option value="" disabled>{{ t('alert.pickRequestType') }}</option>
              <option v-for="type in requestTypes.data.value" :key="type.id" :value="type.id">
                {{ type.name }}
              </option>
            </select>
          </div>
          <button
            type="submit"
            :class="secondaryButtonClass"
            :disabled="requestTypeId === '' || action.isPending.value"
          >
            {{ t('alert.makeRequest') }}
          </button>
        </form>

        <p v-if="action.error.value" role="alert" class="text-sm text-red-600 dark:text-red-400">
          {{ t('alert.actionFailed') }}
        </p>
      </article>
    </QueryState>
  </section>
</template>
