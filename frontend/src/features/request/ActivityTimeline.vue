<script setup lang="ts">
import { useI18n } from 'vue-i18n'
import type { Activity, Actor } from './api'
import { attachmentUrl, formatSize } from './attachments'
import { formatDateTime } from './format'
import { segmentsOf } from './linkify'

const props = defineProps<{ activities: Activity[]; showRuleNames?: boolean }>()

const { t } = useI18n()

function nameOf(actor: Actor): string {
  if (actor.type === 'PERSON') {
    return actor.displayName
  }
  return props.showRuleNames
    ? t('request.activity.rule', { name: actor.name })
    : t('request.activity.support')
}

function describe(activity: Activity): string {
  const actor =
    activity.actor.type === 'PERSON'
      ? t('request.activity.person', { name: activity.actor.displayName })
      : nameOf(activity.actor)
  const change = activity.change
  switch (change.type) {
    case 'STATUS_CHANGED':
      return t('request.activity.statusChanged', {
        actor,
        from: change.from.name,
        to: change.to.name,
      })
    case 'ASSIGNEE_CHANGED':
      return change.to === null
        ? t('request.activity.unassigned', { actor })
        : t('request.activity.assigned', { actor, to: change.to.displayName })
    case 'PRIORITY_CHANGED':
      return t('request.activity.priorityChanged', {
        actor,
        from: t(`request.priority.${change.from}`),
        to: t(`request.priority.${change.to}`),
      })
    case 'APPROVAL_DECIDED':
      return t(`request.activity.${change.decision === 'APPROVED' ? 'approved' : 'declined'}`, {
        actor,
      })
    case 'PROBLEM_LINKED':
      return change.to === null
        ? t('request.activity.problemUnlinked', { actor, from: change.from ?? '' })
        : t('request.activity.problemLinked', { actor, to: change.to })
    case 'CHANGE_PLANNED':
      return t('request.activity.changePlanned', {
        actor,
        risk: t(`request.risk.${change.risk}`),
      })
    case 'COMMENTED':
      return ''
  }
}
</script>

<template>
  <p v-if="activities.length === 0" class="text-sm text-slate-500 dark:text-slate-400">
    {{ t('request.activity.empty') }}
  </p>
  <ol v-else class="space-y-4">
    <li v-for="(activity, index) in activities" :key="index">
      <article
        v-if="activity.change.type === 'COMMENTED'"
        :class="[
          'rounded-xl border px-4 py-3',
          activity.change.internal
            ? 'border-amber-200 bg-amber-50 dark:border-amber-500/30 dark:bg-amber-500/10'
            : 'border-slate-200 bg-white dark:border-slate-800 dark:bg-slate-900',
        ]"
      >
        <header class="flex flex-wrap items-baseline gap-x-2 text-sm">
          <span class="font-medium">{{ nameOf(activity.actor) }}</span>
          <span
            v-if="activity.actor.type === 'RULE'"
            class="rounded-full bg-violet-100 px-2 py-0.5 text-xs font-medium text-violet-800 dark:bg-violet-500/20 dark:text-violet-200"
          >
            {{ t('request.activity.automated') }}
          </span>
          <span
            v-if="activity.change.internal"
            class="rounded-full bg-amber-100 px-2 py-0.5 text-xs font-medium text-amber-800 dark:bg-amber-500/20 dark:text-amber-200"
          >
            {{ t('request.activity.internal') }}
          </span>
          <time :datetime="activity.at" class="text-xs text-slate-500">
            {{ formatDateTime(activity.at) }}
          </time>
        </header>
        <p
          v-if="activity.change.body !== ''"
          class="mt-1.5 text-sm break-words whitespace-pre-wrap"
        >
          <template v-for="(segment, position) in segmentsOf(activity.change.body)" :key="position">
            <a
              v-if="segment.link"
              :href="segment.text"
              rel="noopener noreferrer"
              class="text-brand-600 underline hover:text-brand-700"
              >{{ segment.text }}</a><template v-else>{{ segment.text }}</template>
          </template>
        </p>
        <ul
          v-if="activity.change.attachments.length > 0"
          :aria-label="t('request.activity.attachments')"
          class="mt-2 flex flex-wrap gap-2"
        >
          <li
            v-for="attachment in activity.change.attachments"
            :key="attachment.id"
            class="max-w-full"
          >
            <a
              :href="attachmentUrl(attachment)"
              class="flex items-center gap-2 rounded-lg border border-slate-200 bg-slate-50 px-2.5 py-1 text-xs hover:border-brand-300 hover:bg-brand-50 dark:border-slate-700 dark:bg-slate-800 dark:hover:bg-slate-700"
            >
              <span aria-hidden="true">📎</span>
              <span class="truncate font-medium text-brand-700 dark:text-brand-100">{{
                attachment.fileName
              }}</span>
              <span class="shrink-0 text-slate-500 dark:text-slate-400">{{
                formatSize(attachment.size)
              }}</span>
            </a>
          </li>
        </ul>
      </article>
      <p v-else class="flex flex-wrap gap-x-2 px-1 text-xs text-slate-500 dark:text-slate-400">
        <span>{{ describe(activity) }}</span>
        <time :datetime="activity.at">{{ formatDateTime(activity.at) }}</time>
      </p>
    </li>
  </ol>
</template>
