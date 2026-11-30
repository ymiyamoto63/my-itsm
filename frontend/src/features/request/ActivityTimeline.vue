<script setup lang="ts">
import { useI18n } from 'vue-i18n'
import type { Activity, Actor } from './api'
import AttachmentLinks from './AttachmentLinks.vue'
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
    case 'LABELS_CHANGED':
      return change.to.length === 0
        ? t('request.activity.labelsCleared', { actor })
        : t('request.activity.labelsChanged', { actor, to: change.to.join(', ') })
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
    case 'TEAM_CHANGED':
      return change.to === null
        ? t('request.activity.teamCleared', { actor, from: change.from ?? '' })
        : t('request.activity.teamChanged', { actor, to: change.to })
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
        <p
          v-if="activity.change.mentioned.length > 0"
          class="mt-1.5 text-xs text-slate-500 dark:text-slate-400"
        >
          {{
            t('request.activity.mentioned', {
              names: activity.change.mentioned.map((person) => person.displayName).join('、'),
            })
          }}
        </p>
        <AttachmentLinks :attachments="activity.change.attachments" class="mt-2" />
      </article>
      <p v-else class="flex flex-wrap gap-x-2 px-1 text-xs text-slate-500 dark:text-slate-400">
        <span>{{ describe(activity) }}</span>
        <time :datetime="activity.at">{{ formatDateTime(activity.at) }}</time>
      </p>
    </li>
  </ol>
</template>
