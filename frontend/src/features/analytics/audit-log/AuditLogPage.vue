<script setup lang="ts">
import { computed, ref } from 'vue'
import { useI18n } from 'vue-i18n'
import { formatDateTime } from '@/features/service-desk/request'
import { secondaryButtonClass } from '@/shared/ui/classes'
import EmptyState from '@/shared/ui/EmptyState.vue'
import QueryState from '@/shared/ui/QueryState.vue'
import { auditAreas, useAuditLog, type AuditArea } from './api'
import { describeChange } from './audit-entry'
import AppPage from '@/shared/ui/AppPage.vue'

const { t } = useI18n()
const area = ref<AuditArea | ''>('')
const log = useAuditLog(area)
const entries = computed(() => log.data.value?.pages.flatMap((page) => page.entries) ?? [])
const choices = computed(() => [
  { value: '' as const, label: t('auditLog.areas.all') },
  ...auditAreas.map((value) => ({ value, label: t(`auditLog.areas.${value}`) })),
])
</script>

<template>
  <AppPage width="wide" :title="t('auditLog.title')" :lead="t('auditLog.lead')">
    <div class="mt-6 space-y-6">
      <div
        role="group"
        :aria-label="t('auditLog.areaFilter')"
        class="inline-flex rounded-lg border border-slate-200 p-0.5 dark:border-slate-700"
      >
        <button
          v-for="choice in choices"
          :key="choice.value"
          type="button"
          class="rounded-md px-3 py-1 text-sm transition"
          :class="
            area === choice.value
              ? 'bg-slate-900 text-white dark:bg-slate-100 dark:text-slate-900'
              : 'text-slate-600 hover:bg-slate-100 dark:text-slate-300 dark:hover:bg-slate-800'
          "
          :aria-pressed="area === choice.value"
          @click="area = choice.value"
        >
          {{ choice.label }}
        </button>
      </div>

      <QueryState :queries="[log]">
        <EmptyState v-if="entries.length === 0" :message="t('auditLog.none')" />
        <ol v-else class="divide-y divide-slate-200 wrap-anywhere dark:divide-slate-800">
          <li v-for="entry in entries" :key="entry.id" class="py-3">
            <div class="flex flex-wrap items-baseline gap-x-2 text-sm">
              <time
                class="text-xs text-slate-500 tabular-nums dark:text-slate-400"
                :datetime="entry.occurredAt"
              >
                {{ formatDateTime(entry.occurredAt) }}
              </time>
              <span class="font-medium">{{ entry.actor.displayName }}</span>
              <span>{{ t(`auditLog.actions.${entry.action}`) }}</span>
              <span v-if="entry.subject !== ''" class="text-slate-600 dark:text-slate-300">{{
                entry.subject
              }}</span>
            </div>
            <ul v-if="entry.changes.length > 0" class="mt-1 space-y-0.5 text-sm">
              <li
                v-for="change in entry.changes.map((item) => describeChange(item, t))"
                :key="change.field"
                class="flex flex-wrap gap-x-1.5 text-slate-600 dark:text-slate-300"
              >
                <span class="text-slate-500 dark:text-slate-400">{{ change.field }}:</span>
                <template v-if="change.before !== null">
                  <del class="decoration-slate-400">{{ change.before }}</del>
                  →
                </template>
                <span class="text-slate-900 dark:text-slate-100">{{ change.after }}</span>
              </li>
            </ul>
          </li>
        </ol>
        <button
          v-if="log.hasNextPage.value"
          type="button"
          :class="secondaryButtonClass"
          :disabled="log.isFetchingNextPage.value"
          @click="log.fetchNextPage()"
        >
          {{ t('auditLog.more') }}
        </button>
      </QueryState>
    </div>
  </AppPage>
</template>
