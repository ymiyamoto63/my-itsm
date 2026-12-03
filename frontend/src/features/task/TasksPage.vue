<script setup lang="ts">
import { computed } from 'vue'
import { useI18n } from 'vue-i18n'
import { useRoute } from 'vue-router'
import { cardClass, emptyStateClass } from '@/shared/ui/classes'
import QueryState from '@/shared/ui/QueryState.vue'
import { taskViews, useTaskList, type TaskView } from './api'

const { t } = useI18n()
const route = useRoute()
const view = computed<TaskView>(
  () => taskViews.find((candidate) => candidate.toLowerCase() === route.query.view) ?? 'MINE',
)
const tasks = useTaskList(view)
</script>

<template>
  <section class="mx-auto max-w-4xl px-6 py-10">
    <h1 class="text-2xl font-bold">{{ t('task.page.title') }}</h1>
    <p class="mt-1 text-sm text-slate-500 dark:text-slate-400">{{ t('task.page.lead') }}</p>

    <nav
      :aria-label="t('task.page.views')"
      class="mt-6 flex flex-wrap gap-1 border-b border-slate-200 dark:border-slate-800"
    >
      <RouterLink
        v-for="candidate in taskViews"
        :key="candidate"
        :to="{ name: 'tasks', query: { view: candidate.toLowerCase() } }"
        :aria-current="candidate === view ? 'page' : undefined"
        class="-mb-px border-b-2 px-3 py-2 text-sm font-medium transition"
        :class="
          candidate === view
            ? 'border-brand-600 text-brand-700 dark:text-brand-100'
            : 'border-transparent text-slate-500 hover:text-slate-700 dark:text-slate-400'
        "
      >
        {{ t(`task.page.view.${candidate}`) }}
      </RouterLink>
    </nav>

    <QueryState :queries="[tasks]">
      <p v-if="tasks.data.value?.length === 0" :class="emptyStateClass">
        {{ t(`task.page.empty.${view}`) }}
      </p>
      <ul v-else :class="[cardClass, 'mt-6 divide-y divide-slate-200 dark:divide-slate-800']">
        <li
          v-for="entry in tasks.data.value"
          :key="entry.task.id"
          class="flex flex-wrap items-baseline gap-x-3 gap-y-1 px-4 py-3 text-sm"
        >
          <span class="min-w-0 flex-1 break-words font-medium">{{ entry.task.title }}</span>
          <span class="text-xs text-slate-500 dark:text-slate-400">
            {{ t(`task.statuses.${entry.task.status}`) }}
            · {{ entry.task.team?.name ?? t('task.card.noTeam') }} ·
            {{ entry.task.assignee?.displayName ?? t('task.card.noAssignee') }}
          </span>
          <RouterLink
            :to="`/queue/${entry.requestKey}`"
            class="basis-full truncate text-xs text-brand-600 hover:underline"
          >
            {{ entry.requestKey }} {{ entry.requestSummary }}
          </RouterLink>
        </li>
      </ul>
    </QueryState>
  </section>
</template>
