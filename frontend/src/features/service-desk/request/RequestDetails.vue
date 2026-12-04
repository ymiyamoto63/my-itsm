<script setup lang="ts">
import { useI18n } from 'vue-i18n'
import { cardClass } from '@/shared/ui/classes'
import { useRequestAttachments, type ServiceRequest } from './api'
import AttachmentLinks from './AttachmentLinks.vue'
import { formatAnswer, formatDateTime } from './format'
import { useSharingName } from './sharing-name'
import ApprovalPanel from './ApprovalPanel.vue'
import StatusBadge from './StatusBadge.vue'
import WorkCategoryBadge from './WorkCategoryBadge.vue'

const props = defineProps<{ request: ServiceRequest; showReporter?: boolean }>()

const { t } = useI18n()
const sharingName = useSharingName()
const attachments = useRequestAttachments(() => props.request.key)
</script>

<template>
  <article :class="[cardClass, 'p-6 sm:p-8']">
    <div class="flex flex-wrap items-start justify-between gap-3">
      <div class="min-w-0">
        <p class="flex items-center gap-2 font-mono text-xs text-slate-500">
          {{ request.key }}
          <WorkCategoryBadge
            v-if="request.workCategory !== 'SERVICE_REQUEST'"
            :category="request.workCategory"
            class="font-sans"
          />
        </p>
        <h1 class="mt-1 text-xl font-bold break-words">{{ request.summary }}</h1>
        <p class="mt-1 text-sm text-slate-500 dark:text-slate-400">
          <template v-if="showReporter || request.sharedWith">
            {{ request.reporter.displayName }} ·
          </template>
          {{ request.requestTypeName }} · {{ formatDateTime(request.createdAt) }}
        </p>
        <p
          v-if="request.reporterOrganizations.length > 0"
          class="mt-2 text-sm text-slate-600 dark:text-slate-300"
          data-test="reporter-organizations"
        >
          {{
            t('request.reporterOrganizations', {
              names: request.reporterOrganizations
                .map((organization) => organization.name)
                .join('、'),
            })
          }}
        </p>
        <p v-if="request.sharedWith" class="mt-2 text-sm" data-test="shared-with">
          <span
            class="rounded-full bg-sky-50 px-2 py-0.5 text-xs text-sky-800 dark:bg-sky-500/15 dark:text-sky-100"
          >
            {{ t('request.sharedWith', { name: sharingName(request.sharedWith) }) }}
          </span>
        </p>
      </div>
      <StatusBadge :status="request.status" />
    </div>

    <ApprovalPanel class="mt-6" :request="request" />

    <dl v-if="request.answers.length > 0" class="mt-6 grid gap-4 text-sm sm:grid-cols-2">
      <div v-for="answer in request.answers" :key="answer.fieldId">
        <dt class="text-slate-500 dark:text-slate-400">{{ answer.label }}</dt>
        <dd class="mt-0.5 whitespace-pre-wrap">
          {{ formatAnswer(answer.kind, answer.value, t('request.answerChecked')) }}
        </dd>
      </div>
    </dl>

    <div v-if="request.details" class="mt-6 border-t border-slate-200 pt-6 dark:border-slate-800">
      <h2 class="text-sm text-slate-500 dark:text-slate-400">{{ t('request.details') }}</h2>
      <p class="mt-1 text-sm whitespace-pre-wrap">{{ request.details }}</p>
    </div>
    <div
      v-if="attachments.data.value?.length"
      class="mt-6 border-t border-slate-200 pt-6 dark:border-slate-800"
    >
      <h2 class="text-sm text-slate-500 dark:text-slate-400">
        {{ t('request.activity.attachments') }}
      </h2>
      <AttachmentLinks :attachments="attachments.data.value" class="mt-2" />
    </div>
  </article>
</template>
