<script setup lang="ts">
import { useI18n } from 'vue-i18n'
import { computed } from 'vue'
import { useRouter } from 'vue-router'
import {
  ActivityTimeline,
  CommentComposer,
  isOpen,
  MailCopiesCard,
  ParticipantsCard,
  RequestDetails,
  SatisfactionCard,
  useActivity,
  useReporterAction,
  useRequest,
} from '@/features/service-desk/request'
import { useCurrentUser } from '@/features/platform/auth'
import { secondaryButtonClass } from '@/shared/ui/classes'
import QueryState from '@/shared/ui/QueryState.vue'
import SharingCard from './SharingCard.vue'
import { ReporterAssets } from '@/features/configuration/asset'
import AppPage from '@/shared/ui/AppPage.vue'

const props = defineProps<{ requestKey: string }>()

const { t } = useI18n()
const request = useRequest(() => props.requestKey)
const activity = useActivity(() => props.requestKey)
const reporterAction = useReporterAction(() => props.requestKey)
const actions = computed(() => new Set(request.data.value?.reporterActions ?? []))
const user = useCurrentUser()
const router = useRouter()
const isReporter = computed(() => request.data.value?.reporter.id === user.data.value?.id)
const canRate = computed(() => {
  const current = request.data.value
  return (
    current !== undefined &&
    current.reporter.id === user.data.value?.id &&
    !isOpen(current.status.category)
  )
})
const historyState = window.history.state as Record<string, unknown> | null
const submitted = historyState?.submitted === true
if (submitted) {
  window.history.replaceState({ ...historyState, submitted: false }, '')
}
</script>

<template>
  <AppPage
    width="narrow"
    :heading="request.data.value ? `${request.data.value.key} ${request.data.value.summary}` : ''"
    :back="{ to: { name: 'my-requests' }, label: t('portal.myRequests') }"
  >
    <p
      v-if="submitted"
      role="status"
      class="mt-4 rounded-xl border border-success-line bg-success-soft px-4 py-3 text-sm text-success-strong"
    >
      {{ t('portal.submitted') }}
    </p>

    <QueryState :queries="[request, activity]" :not-found="t('portal.requestNotFound')">
      <template v-if="request.data.value">
        <RequestDetails class="mt-4" :request="request.data.value" />
        <div
          v-if="actions.has('RESOLVE') || actions.has('REOPEN')"
          class="mt-4 flex flex-wrap items-center justify-end gap-3"
        >
          <p v-if="reporterAction.isError.value" role="alert" class="text-sm text-danger">
            {{ t('portal.actionFailed') }}
          </p>
          <p v-if="actions.has('REOPEN')" class="text-sm text-muted">
            {{ t('portal.reopenHint') }}
          </p>
          <button
            v-if="actions.has('RESOLVE')"
            type="button"
            :class="secondaryButtonClass"
            :disabled="reporterAction.isPending.value"
            @click="reporterAction.mutate('resolve')"
          >
            {{ t('portal.resolve') }}
          </button>
          <button
            v-if="actions.has('REOPEN')"
            type="button"
            :class="secondaryButtonClass"
            :disabled="reporterAction.isPending.value"
            @click="reporterAction.mutate('reopen')"
          >
            {{ t('portal.reopen') }}
          </button>
        </div>
        <SatisfactionCard v-if="canRate" class="mt-6" :request-key="requestKey" can-rate />
        <section v-if="activity.data.value" class="mt-8">
          <h2 class="mb-3 text-sm font-semibold">{{ t('request.activity.title') }}</h2>
          <ActivityTimeline :activities="activity.data.value" />
        </section>
        <CommentComposer
          v-if="actions.has('REPLY')"
          class="mt-6"
          :request-key="requestKey"
          author="reporter"
        />
        <p
          v-else-if="request.data.value.status.category === 'CLOSED'"
          class="mt-6 text-sm text-muted"
        >
          {{ t('portal.closed') }}
        </p>
        <div class="mt-8 space-y-6 border-t border-line pt-6" data-test="request-settings">
          <SharingCard v-if="isReporter" :request="request.data.value" />
          <ReporterAssets :request-key="request.data.value.key" />
          <ParticipantsCard
            v-if="user.data.value && (isReporter || request.data.value.participants.length > 0)"
            :request="request.data.value"
            :can-manage="isReporter"
            :viewer-id="user.data.value.id"
            @left="router.push({ name: 'my-requests' })"
          />
          <MailCopiesCard :request-key="request.data.value.key" :can-manage="isReporter" />
        </div>
      </template>
    </QueryState>
  </AppPage>
</template>
