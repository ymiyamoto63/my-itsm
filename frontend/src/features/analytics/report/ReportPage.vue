<script setup lang="ts">
import { computed, ref, watch } from 'vue'
import { useI18n } from 'vue-i18n'
import { useSupportDesks } from '@/features/platform/support-desk'
import { useDurationText } from '@/features/service-desk/queue'
import { WorkCategoryBadge } from '@/features/service-desk/request'
import {
  cardClass,
  emptyStateClass,
  inlineInputClass,
  inputClass,
  quietButtonClass,
  secondaryButtonClass,
} from '@/shared/ui/classes'
import QueryState from '@/shared/ui/QueryState.vue'
import { reportExportUrl, useReport } from './api'
import { achievement, changeSuccessRate, firstContactRate, summarize } from './report-summary'

const MAX_DAYS = 92
const DAY = 24 * 60 * 60 * 1000

const { t } = useI18n()
const durationText = useDurationText()
const supportDesks = useSupportDesks()
const supportDeskKey = ref('')
const recentDays = ref<number | null>(30)
const chosenFrom = ref('')
const chosenTo = ref('')

watch(
  () => supportDesks.data.value,
  (loaded) => {
    if (supportDeskKey.value === '' && loaded && loaded.length > 0) {
      supportDeskKey.value = loaded[0]?.key ?? ''
    }
  },
  { immediate: true },
)

const validPeriod = computed(() => {
  if (recentDays.value !== null) return true
  const span = (Date.parse(chosenTo.value) - Date.parse(chosenFrom.value)) / DAY
  return span >= 0 && span < MAX_DAYS
})

const query = computed(() => {
  if (supportDeskKey.value === '' || !validPeriod.value) return null
  const period =
    recentDays.value === null
      ? { from: chosenFrom.value, to: chosenTo.value }
      : { days: recentDays.value }
  return { supportDeskKey: supportDeskKey.value, period }
})
const report = useReport(query)
const summary = computed(() => (report.data.value ? summarize(report.data.value) : null))

function shownDay(position: 'first' | 'last'): string {
  const days = report.data.value?.days ?? []
  return (position === 'first' ? days[0] : days.at(-1))?.date ?? ''
}

function chooseDates(change: { from?: string; to?: string }) {
  if (recentDays.value !== null) {
    chosenFrom.value = shownDay('first')
    chosenTo.value = shownDay('last')
    recentDays.value = null
  }
  chosenFrom.value = change.from ?? chosenFrom.value
  chosenTo.value = change.to ?? chosenTo.value
}

const from = computed({
  get: () => (recentDays.value === null ? chosenFrom.value : shownDay('first')),
  set: (value: string) => {
    chooseDates({ from: value })
  },
})
const to = computed({
  get: () => (recentDays.value === null ? chosenTo.value : shownDay('last')),
  set: (value: string) => {
    chooseDates({ to: value })
  },
})

function choose(days: number) {
  recentDays.value = days
}

const dayFormat = new Intl.DateTimeFormat('ja-JP', { month: 'numeric', day: 'numeric' })
const percent = new Intl.NumberFormat('ja-JP', { style: 'percent', maximumFractionDigits: 1 })
const average = new Intl.NumberFormat('ja-JP', { maximumFractionDigits: 2 })

function dayLabel(date: string) {
  return dayFormat.format(new Date(`${date}T00:00:00`))
}

function height(count: number) {
  const busiest = summary.value?.busiestDay ?? 0
  return busiest === 0 ? '0%' : `${String((count / busiest) * 100)}%`
}

function slaHint(metric: 'FIRST_RESPONSE' | 'RESOLUTION') {
  const result = report.data.value?.sla.find((entry) => entry.metric === metric)
  return t('report.slaHint', { met: result?.met ?? 0, breached: result?.breached ?? 0 })
}

function meanLabel(minutes: number | null) {
  return minutes === null ? t('report.noSpeed') : durationText(minutes)
}

function percentLabel(rate: number | null) {
  return rate === null ? t('report.noSla') : percent.format(rate)
}

function rateLabel(result: { met: number; breached: number }) {
  return percentLabel(achievement(result))
}

const tileClass = [cardClass, 'p-4']
</script>

<template>
  <section class="mx-auto max-w-5xl px-6 py-8">
    <h1 class="text-xl font-semibold">{{ t('report.title') }}</h1>
    <p class="mt-1 text-sm text-slate-500 dark:text-slate-400">{{ t('report.lead') }}</p>

    <p v-if="supportDesks.data.value?.length === 0" :class="emptyStateClass">
      {{ t('report.noSupportDesks') }}
    </p>
    <template v-else>
      <div class="mt-6 flex flex-wrap items-end gap-3">
        <label class="text-sm">
          <span class="text-slate-600 dark:text-slate-300">{{ t('report.supportDesk') }}</span>
          <select v-model="supportDeskKey" :class="[inlineInputClass, 'mt-1 block w-56']">
            <option
              v-for="supportDesk in supportDesks.data.value"
              :key="supportDesk.key"
              :value="supportDesk.key"
            >
              {{ supportDesk.name }} ({{ supportDesk.key }})
            </option>
          </select>
        </label>
        <label class="text-sm">
          <span class="text-slate-600 dark:text-slate-300">{{ t('report.from') }}</span>
          <input v-model="from" type="date" :class="[inputClass, 'mt-1']" />
        </label>
        <label class="text-sm">
          <span class="text-slate-600 dark:text-slate-300">{{ t('report.to') }}</span>
          <input v-model="to" type="date" :class="[inputClass, 'mt-1']" />
        </label>
        <div class="flex gap-2">
          <button
            v-for="days in [7, 30, 90]"
            :key="days"
            type="button"
            :class="[secondaryButtonClass, recentDays === days ? 'ring-2 ring-brand-400' : '']"
            :aria-pressed="recentDays === days"
            @click="choose(days)"
          >
            {{ t('report.preset', { days }) }}
          </button>
        </div>
        <a v-if="query" :href="reportExportUrl(query)" download :class="quietButtonClass">
          {{ t('report.exportCsv') }}
        </a>
      </div>
      <p v-if="!validPeriod" role="alert" class="mt-3 text-sm text-red-600">
        {{ t('report.invalidPeriod') }}
      </p>

      <QueryState v-if="query" :queries="[report]">
        <template v-if="report.data.value && summary">
          <div class="mt-6 grid grid-cols-2 gap-3 md:grid-cols-5">
            <div :class="tileClass" role="group" :aria-label="t('report.created')">
              <p class="text-xs text-slate-500 dark:text-slate-400">{{ t('report.created') }}</p>
              <p class="mt-1 text-2xl font-semibold">{{ summary.created }}</p>
              <p class="mt-1 text-xs text-slate-500">{{ t('report.createdHint') }}</p>
            </div>
            <div :class="tileClass" role="group" :aria-label="t('report.resolved')">
              <p class="text-xs text-slate-500 dark:text-slate-400">{{ t('report.resolved') }}</p>
              <p class="mt-1 text-2xl font-semibold">{{ summary.resolved }}</p>
              <p class="mt-1 text-xs text-slate-500">{{ t('report.resolvedHint') }}</p>
            </div>
            <div :class="tileClass" role="group" :aria-label="t('report.firstResponse')">
              <p class="text-xs text-slate-500 dark:text-slate-400">
                {{ t('report.firstResponse') }}
              </p>
              <p class="mt-1 text-2xl font-semibold">
                {{
                  summary.firstResponseRate === null
                    ? t('report.noSla')
                    : percent.format(summary.firstResponseRate)
                }}
              </p>
              <p class="mt-1 text-xs text-slate-500">{{ slaHint('FIRST_RESPONSE') }}</p>
            </div>
            <div :class="tileClass" role="group" :aria-label="t('report.resolution')">
              <p class="text-xs text-slate-500 dark:text-slate-400">{{ t('report.resolution') }}</p>
              <p class="mt-1 text-2xl font-semibold">
                {{
                  summary.resolutionRate === null
                    ? t('report.noSla')
                    : percent.format(summary.resolutionRate)
                }}
              </p>
              <p class="mt-1 text-xs text-slate-500">{{ slaHint('RESOLUTION') }}</p>
            </div>
            <div :class="tileClass" role="group" :aria-label="t('report.satisfaction')">
              <p class="text-xs text-slate-500 dark:text-slate-400">
                {{ t('report.satisfaction') }}
              </p>
              <p class="mt-1 text-2xl font-semibold">
                <template v-if="summary.averageRating === null">{{
                  t('report.noRatings')
                }}</template>
                <template v-else>
                  <span class="text-amber-400" aria-hidden="true">★</span>
                  {{ average.format(summary.averageRating) }}
                </template>
              </p>
              <p class="mt-1 text-xs text-slate-500">
                {{ t('report.satisfactionHint', { count: summary.ratingCount }) }}
              </p>
            </div>
          </div>

          <section
            :class="[cardClass, 'mt-6 grid gap-4 p-5 sm:grid-cols-2 lg:grid-cols-4']"
            :aria-label="t('report.speed')"
          >
            <h2 class="text-sm font-semibold sm:col-span-2 lg:col-span-4">
              {{ t('report.speed') }}
            </h2>
            <div role="group" :aria-label="t('report.meanToRespond')">
              <p class="text-xs text-slate-500 dark:text-slate-400">
                {{ t('report.meanToRespond') }}
              </p>
              <p class="mt-1 text-2xl font-semibold">
                {{ meanLabel(report.data.value.speed.meanMinutesToRespond) }}
              </p>
              <p class="mt-1 text-xs text-slate-500">
                {{ t('report.respondedHint', { count: report.data.value.speed.responded }) }}
              </p>
            </div>
            <div role="group" :aria-label="t('report.meanToResolve')">
              <p class="text-xs text-slate-500 dark:text-slate-400">
                {{ t('report.meanToResolve') }}
              </p>
              <p class="mt-1 text-2xl font-semibold">
                {{ meanLabel(report.data.value.speed.meanMinutesToResolve) }}
              </p>
              <p class="mt-1 text-xs text-slate-500">
                {{ t('report.resolvedSpeedHint', { count: report.data.value.speed.resolved }) }}
              </p>
            </div>
            <div role="group" :aria-label="t('report.firstContact')">
              <p class="text-xs text-slate-500 dark:text-slate-400">
                {{ t('report.firstContact') }}
              </p>
              <p class="mt-1 text-2xl font-semibold">
                {{ percentLabel(firstContactRate(report.data.value)) }}
              </p>
              <p class="mt-1 text-xs text-slate-500">
                {{
                  t('report.firstContactHint', {
                    resolved: report.data.value.firstContact.resolved,
                    count: report.data.value.firstContact.resolvedAtFirstContact,
                  })
                }}
              </p>
            </div>
            <div role="group" :aria-label="t('report.changeSuccess')">
              <p class="text-xs text-slate-500 dark:text-slate-400">
                {{ t('report.changeSuccess') }}
              </p>
              <p class="mt-1 text-2xl font-semibold">
                {{ percentLabel(changeSuccessRate(report.data.value)) }}
              </p>
              <p class="mt-1 text-xs text-slate-500">
                {{
                  t('report.changeHint', {
                    changes: report.data.value.changes.changes,
                    reviewed:
                      report.data.value.changes.succeeded +
                      report.data.value.changes.partlySucceeded +
                      report.data.value.changes.failed,
                    succeeded: report.data.value.changes.succeeded,
                    partly: report.data.value.changes.partlySucceeded,
                    failed: report.data.value.changes.failed,
                  })
                }}
              </p>
            </div>
          </section>

          <section
            v-if="report.data.value.customSla.length > 0"
            :class="[cardClass, 'mt-6 p-5']"
            :aria-label="t('report.customSla')"
          >
            <h2 class="text-sm font-semibold">{{ t('report.customSla') }}</h2>
            <ul class="mt-3 space-y-2 text-sm">
              <li
                v-for="row in report.data.value.customSla"
                :key="row.metric"
                class="flex items-center justify-between gap-3"
                :aria-label="
                  t('report.customSlaRow', {
                    metric: row.metric,
                    rate: rateLabel(row),
                    met: row.met,
                    breached: row.breached,
                  })
                "
              >
                <span class="truncate">{{ row.metric }}</span>
                <span class="flex items-baseline gap-3">
                  <span class="text-lg font-semibold tabular-nums">{{ rateLabel(row) }}</span>
                  <span class="text-xs text-slate-500">{{
                    t('report.slaHint', { met: row.met, breached: row.breached })
                  }}</span>
                </span>
              </li>
            </ul>
          </section>

          <section :class="[cardClass, 'mt-6 p-5']" :aria-label="t('report.daily')">
            <div class="flex items-center justify-between">
              <h2 class="text-sm font-semibold">{{ t('report.daily') }}</h2>
              <p class="flex gap-3 text-xs text-slate-500">
                <span
                  ><span class="mr-1 inline-block size-2 rounded-sm bg-brand-500" />{{
                    t('report.created')
                  }}</span
                >
                <span
                  ><span class="mr-1 inline-block size-2 rounded-sm bg-emerald-500" />{{
                    t('report.resolved')
                  }}</span
                >
              </p>
            </div>
            <ol class="mt-4 flex h-40 items-end gap-px">
              <li
                v-for="day in report.data.value.days"
                :key="day.date"
                class="flex h-full min-w-0 flex-1 items-end gap-px"
                :title="
                  t('report.dailyBar', {
                    date: dayLabel(day.date),
                    created: day.created,
                    resolved: day.resolved,
                  })
                "
                :aria-label="
                  t('report.dailyBar', {
                    date: dayLabel(day.date),
                    created: day.created,
                    resolved: day.resolved,
                  })
                "
              >
                <span
                  class="flex-1 rounded-t-sm bg-brand-500"
                  :style="{ height: height(day.created) }"
                />
                <span
                  class="flex-1 rounded-t-sm bg-emerald-500"
                  :style="{ height: height(day.resolved) }"
                />
              </li>
            </ol>
            <div class="mt-1 flex justify-between text-xs text-slate-500">
              <span>{{ dayLabel(report.data.value.days[0]?.date ?? from) }}</span>
              <span>{{ dayLabel(report.data.value.days.at(-1)?.date ?? to) }}</span>
            </div>
          </section>

          <p v-if="summary.created === 0" :class="emptyStateClass">{{ t('report.nothing') }}</p>
          <div v-else class="mt-6 grid gap-6 md:grid-cols-3">
            <section :class="[cardClass, 'p-5']" :aria-label="t('report.byAssignee')">
              <h2 class="text-sm font-semibold">{{ t('report.byAssignee') }}</h2>
              <table class="mt-3 w-full text-sm">
                <thead class="text-xs text-slate-500">
                  <tr>
                    <th class="text-left font-normal"></th>
                    <th class="text-right font-normal">{{ t('report.total') }}</th>
                    <th class="text-right font-normal">{{ t('report.open') }}</th>
                  </tr>
                </thead>
                <tbody>
                  <tr v-for="row in report.data.value.byAssignee" :key="row.assignee?.id ?? ''">
                    <td class="py-1">{{ row.assignee?.displayName ?? t('report.unassigned') }}</td>
                    <td class="py-1 text-right tabular-nums">{{ row.total }}</td>
                    <td class="py-1 text-right tabular-nums">{{ row.open }}</td>
                  </tr>
                </tbody>
              </table>
            </section>
            <section :class="[cardClass, 'p-5']" :aria-label="t('report.byWorkCategory')">
              <h2 class="text-sm font-semibold">{{ t('report.byWorkCategory') }}</h2>
              <ul class="mt-3 space-y-2 text-sm">
                <li
                  v-for="row in report.data.value.byWorkCategory"
                  :key="row.category"
                  class="flex items-center justify-between"
                >
                  <WorkCategoryBadge :category="row.category" />
                  <span class="tabular-nums">{{ row.total }}</span>
                </li>
              </ul>
            </section>
            <section :class="[cardClass, 'p-5']" :aria-label="t('report.byRequestType')">
              <h2 class="text-sm font-semibold">{{ t('report.byRequestType') }}</h2>
              <ul class="mt-3 space-y-2 text-sm">
                <li
                  v-for="row in report.data.value.byRequestType"
                  :key="row.name"
                  class="flex items-center justify-between gap-2"
                >
                  <span class="truncate">{{ row.name }}</span>
                  <span class="tabular-nums">{{ row.total }}</span>
                </li>
              </ul>
            </section>
          </div>
        </template>
      </QueryState>
    </template>
  </section>
</template>
