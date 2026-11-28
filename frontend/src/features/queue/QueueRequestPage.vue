<script setup lang="ts">
import { useI18n } from 'vue-i18n'
import { ActivityTimeline, RequestDetails, useActivity, useRequest } from '@/features/request'
import QueryState from '@/shared/ui/QueryState.vue'
import CommentComposer from './CommentComposer.vue'
import RequestControls from './RequestControls.vue'

const props = defineProps<{ requestKey: string }>()

const { t } = useI18n()
const request = useRequest(() => props.requestKey)
const activity = useActivity(() => props.requestKey)
</script>

<template>
  <section class="mx-auto max-w-7xl px-6 py-8">
    <RouterLink
      :to="{ name: 'queue' }"
      class="text-sm text-slate-500 hover:text-slate-700 dark:text-slate-400"
    >
      ← {{ t('queue.back') }}
    </RouterLink>

    <QueryState :queries="[request, activity]" :not-found="t('queue.notFound')">
      <div
        v-if="request.data.value"
        class="mt-4 grid items-start gap-6 lg:grid-cols-[minmax(0,1fr)_20rem]"
      >
        <div class="space-y-6">
          <RequestDetails :request="request.data.value" show-reporter />
          <section>
            <h2 class="mb-3 text-sm font-semibold">{{ t('request.activity.title') }}</h2>
            <ActivityTimeline v-if="activity.data.value" :activities="activity.data.value" />
          </section>
          <CommentComposer :request-key="requestKey" />
        </div>
        <RequestControls :request="request.data.value" />
      </div>
    </QueryState>
  </section>
</template>
