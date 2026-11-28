<script setup lang="ts">
import { useI18n } from 'vue-i18n'
import {
  ActivityTimeline,
  formatDateTime,
  StatusBadge,
  useActivity,
  useRequest,
} from '@/features/request'
import { HttpError } from '@/shared/api/http'
import { cardClass } from '@/shared/ui/classes'

const props = defineProps<{ requestKey: string }>()

const { t } = useI18n()
const request = useRequest(() => props.requestKey)
const activity = useActivity(() => props.requestKey)
const historyState = window.history.state as Record<string, unknown> | null
const submitted = historyState?.submitted === true
if (submitted) {
  window.history.replaceState({ ...historyState, submitted: false }, '')
}
</script>

<template>
  <section class="mx-auto max-w-3xl px-6 py-8">
    <RouterLink
      :to="{ name: 'my-requests' }"
      class="text-sm text-slate-500 hover:text-slate-700 dark:text-slate-400"
    >
      ← {{ t('portal.myRequests') }}
    </RouterLink>

    <p
      v-if="submitted"
      role="status"
      class="mt-4 rounded-xl border border-emerald-200 bg-emerald-50 px-4 py-3 text-sm text-emerald-800 dark:border-emerald-500/30 dark:bg-emerald-500/10 dark:text-emerald-200"
    >
      {{ t('portal.submitted') }}
    </p>

    <p v-if="request.isPending.value" class="mt-6 text-sm text-slate-500">
      {{ t('common.loading') }}
    </p>
    <p v-else-if="request.isError.value" role="alert" class="mt-6 text-sm text-red-600">
      {{
        request.error.value instanceof HttpError && request.error.value.status === 404
          ? t('portal.requestNotFound')
          : t('common.loadFailed')
      }}
    </p>
    <article v-else-if="request.data.value" :class="[cardClass, 'mt-4 p-6 sm:p-8']">
      <div class="flex flex-wrap items-start justify-between gap-3">
        <div class="min-w-0">
          <p class="font-mono text-xs text-slate-500">{{ request.data.value.key }}</p>
          <h1 class="mt-1 text-xl font-bold break-words">{{ request.data.value.summary }}</h1>
        </div>
        <StatusBadge :status="request.data.value.status" />
      </div>

      <dl class="mt-6 grid gap-x-6 gap-y-4 text-sm sm:grid-cols-2">
        <div>
          <dt class="text-slate-500 dark:text-slate-400">{{ t('portal.requestType') }}</dt>
          <dd class="mt-0.5">{{ request.data.value.requestTypeName }}</dd>
        </div>
        <div>
          <dt class="text-slate-500 dark:text-slate-400">{{ t('portal.createdAt') }}</dt>
          <dd class="mt-0.5">{{ formatDateTime(request.data.value.createdAt) }}</dd>
        </div>
        <div
          v-for="answer in request.data.value.answers"
          :key="answer.fieldId"
          class="sm:col-span-2"
        >
          <dt class="text-slate-500 dark:text-slate-400">{{ answer.label }}</dt>
          <dd class="mt-0.5 whitespace-pre-wrap">{{ answer.value }}</dd>
        </div>
      </dl>

      <div
        v-if="request.data.value.details"
        class="mt-6 border-t border-slate-200 pt-6 dark:border-slate-800"
      >
        <h2 class="text-sm text-slate-500 dark:text-slate-400">{{ t('portal.details') }}</h2>
        <p class="mt-1 text-sm whitespace-pre-wrap">{{ request.data.value.details }}</p>
      </div>
    </article>

    <section v-if="request.data.value && activity.data.value" class="mt-8">
      <h2 class="mb-3 text-sm font-semibold">{{ t('request.activity.title') }}</h2>
      <ActivityTimeline :activities="activity.data.value" />
    </section>
  </section>
</template>
