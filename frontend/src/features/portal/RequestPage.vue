<script setup lang="ts">
import { useI18n } from 'vue-i18n'
import { ActivityTimeline, RequestDetails, useActivity, useRequest } from '@/features/request'
import QueryState from '@/shared/ui/QueryState.vue'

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

    <QueryState :queries="[request, activity]" :not-found="t('portal.requestNotFound')">
      <template v-if="request.data.value">
        <RequestDetails class="mt-4" :request="request.data.value" />
        <section v-if="activity.data.value" class="mt-8">
          <h2 class="mb-3 text-sm font-semibold">{{ t('request.activity.title') }}</h2>
          <ActivityTimeline :activities="activity.data.value" />
        </section>
      </template>
    </QueryState>
  </section>
</template>
