<script setup lang="ts">
import { computed, ref } from 'vue'
import { useI18n } from 'vue-i18n'
import { useServiceChoice } from '@/features/platform/department'
import { useDurationText } from '@/features/service-desk/queue'
import { WorkCategoryBadge } from '@/features/service-desk/request'
import {
  cardClass,
  inlineInputClass,
  inputClass,
  quietButtonClass,
  secondaryButtonClass,
  tableHeadClass,
} from '@/shared/ui/classes'
import EmptyState from '@/shared/ui/EmptyState.vue'
import QueryState from '@/shared/ui/QueryState.vue'
import { reportExportUrl, useReport } from './api'
import ReportValue from './ReportValue.vue'
import { achievement, changeSuccessRate, firstContactRate, summarize } from './report-summary'
import AppPage from '@/shared/ui/AppPage.vue'

const MAX_DAYS = 92
const DAY = 24 * 60 * 60 * 1000

const { t } = useI18n()
const durationText = useDurationText()
const { itServiceKey, itServices } = useServiceChoice('reports')
const recentDays = ref<number | null>(30)
const chosenFrom = ref('')
const chosenTo = ref('')

const validPeriod = computed(() => {
  if (recentDays.value !== null) return true
  const span = (Date.parse(chosenTo.value) - Date.parse(chosenFrom.value)) / DAY
  return span >= 0 && span < MAX_DAYS
})

const query = computed(() => {
  if (itServiceKey.value === '' || !validPeriod.value) return null
  const period =
    recentDays.value === null
      ? { from: chosenFrom.value, to: chosenTo.value }
      : { days: recentDays.value }
  return { itServiceKey: itServiceKey.value, period }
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

function meanLabel(minutes: number | null) {
  return minutes === null ? null : durationText(minutes)
}

function percentLabel(rate: number | null) {
  return rate === null ? null : percent.format(rate)
}

function rateLabel(result: { met: number; breached: number }) {
  return percentLabel(achievement(result))
}

const tileClass = [cardClass, 'p-4']
</script>

<template>
  <AppPage :title="t('report.title')" :lead="t('report.lead')"
    ><EmptyState
      v-if="itServices.data.value?.length === 0"
      class="mt-6"
      :message="t('report.noItServices')"
    />
    <template v-else>
      <div class="mt-6 flex flex-wrap items-end gap-3">
        <label class="text-sm">
          <span class="text-secondary">{{ t('report.itService') }}</span>
          <select v-model="itServiceKey" :class="[inlineInputClass, 'mt-1 block w-56']">
            <option
              v-for="itService in itServices.data.value"
              :key="itService.key"
              :value="itService.key"
            >
              {{ itService.name }} ({{ itService.key }})
            </option>
          </select>
        </label>
        <label class="text-sm">
          <span class="text-secondary">{{ t('report.from') }}</span>
          <input v-model="from" type="date" :class="[inputClass, 'mt-1']" />
        </label>
        <label class="text-sm">
          <span class="text-secondary">{{ t('report.to') }}</span>
          <input v-model="to" type="date" :class="[inputClass, 'mt-1']" />
        </label>
        <div class="flex gap-2">
          <button
            v-for="days in [7, 30, 90]"
            :key="days"
            type="button"
            :class="[secondaryButtonClass, recentDays === days ? 'ring-2 ring-primary' : '']"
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
      <p v-if="!validPeriod" role="alert" class="mt-3 text-sm text-danger">
        {{ t('report.invalidPeriod') }}
      </p>

      <QueryState v-if="query" :queries="[report]">
        <template v-if="report.data.value && summary">
          <div class="mt-6 grid grid-cols-2 gap-3 md:grid-cols-3">
            <div :class="tileClass" role="group" :aria-label="t('report.created')">
              <p class="text-xs text-muted">{{ t('report.created') }}</p>
              <p class="mt-1 text-2xl font-semibold">{{ summary.created }}</p>
              <p class="mt-1 text-xs text-muted">{{ t('report.createdHint') }}</p>
            </div>
            <div :class="tileClass" role="group" :aria-label="t('report.resolved')">
              <p class="text-xs text-muted">{{ t('report.resolved') }}</p>
              <p class="mt-1 text-2xl font-semibold">{{ summary.resolved }}</p>
              <p class="mt-1 text-xs text-muted">{{ t('report.resolvedHint') }}</p>
            </div>
            <div :class="tileClass" role="group" :aria-label="t('report.satisfaction')">
              <p class="text-xs text-muted">
                {{ t('report.satisfaction') }}
              </p>
              <p class="mt-1 text-2xl font-semibold">
                <ReportValue
                  v-if="summary.averageRating === null"
                  :value="null"
                  :empty="t('report.noRatings')"
                />
                <template v-else>
                  <span class="text-rating" aria-hidden="true">★</span>
                  {{ average.format(summary.averageRating) }}
                </template>
              </p>
              <p class="mt-1 text-xs text-muted">
                {{ t('report.satisfactionHint', { count: summary.ratingCount }) }}
              </p>
            </div>
          </div>

          <section
            v-if="report.data.value.sla.length > 0"
            :class="[cardClass, 'mt-6 p-5']"
            :aria-label="t('report.sla')"
          >
            <h2 class="text-sm font-semibold">{{ t('report.sla') }}</h2>
            <ul class="mt-3 space-y-2 text-sm">
              <li
                v-for="row in report.data.value.sla"
                :key="row.metric"
                class="flex items-center justify-between gap-3"
                :aria-label="
                  t('report.slaRow', {
                    metric: row.metric,
                    rate: rateLabel(row) ?? t('report.noSla'),
                    met: row.met,
                    breached: row.breached,
                  })
                "
              >
                <span class="truncate">{{ row.metric }}</span>
                <span class="flex items-baseline gap-3">
                  <span class="text-lg font-semibold tabular-nums"
                    ><ReportValue :value="rateLabel(row)" :empty="t('report.noSla')"
                  /></span>
                  <span class="text-xs text-muted">{{
                    t('report.slaHint', { met: row.met, breached: row.breached })
                  }}</span>
                </span>
              </li>
            </ul>
          </section>

          <section
            :class="[cardClass, 'mt-6 grid gap-4 p-5 sm:grid-cols-2 xl:grid-cols-4']"
            :aria-label="t('report.speed')"
          >
            <h2 class="text-sm font-semibold sm:col-span-2 xl:col-span-4">
              {{ t('report.speed') }}
            </h2>
            <div role="group" :aria-label="t('report.meanToRespond')">
              <p class="text-xs text-muted">
                {{ t('report.meanToRespond') }}
              </p>
              <p class="mt-1 text-2xl font-semibold">
                <ReportValue
                  :value="meanLabel(report.data.value.speed.meanMinutesToRespond)"
                  :empty="t('report.noSpeed')"
                />
              </p>
              <p class="mt-1 text-xs text-muted">
                {{ t('report.respondedHint', { count: report.data.value.speed.responded }) }}
              </p>
            </div>
            <div role="group" :aria-label="t('report.meanToResolve')">
              <p class="text-xs text-muted">
                {{ t('report.meanToResolve') }}
              </p>
              <p class="mt-1 text-2xl font-semibold">
                <ReportValue
                  :value="meanLabel(report.data.value.speed.meanMinutesToResolve)"
                  :empty="t('report.noSpeed')"
                />
              </p>
              <p class="mt-1 text-xs text-muted">
                {{ t('report.resolvedSpeedHint', { count: report.data.value.speed.resolved }) }}
              </p>
            </div>
            <div role="group" :aria-label="t('report.firstContact')">
              <p class="text-xs text-muted">
                {{ t('report.firstContact') }}
              </p>
              <p class="mt-1 text-2xl font-semibold">
                <ReportValue
                  :value="percentLabel(firstContactRate(report.data.value))"
                  :empty="t('report.noSla')"
                />
              </p>
              <p class="mt-1 text-xs text-muted">
                {{
                  t('report.firstContactHint', {
                    resolved: report.data.value.firstContact.resolved,
                    count: report.data.value.firstContact.resolvedAtFirstContact,
                  })
                }}
              </p>
            </div>
            <div role="group" :aria-label="t('report.changeSuccess')">
              <p class="text-xs text-muted">
                {{ t('report.changeSuccess') }}
              </p>
              <p class="mt-1 text-2xl font-semibold">
                <ReportValue
                  :value="percentLabel(changeSuccessRate(report.data.value))"
                  :empty="t('report.noSla')"
                />
              </p>
              <p class="mt-1 text-xs text-muted">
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

          <section :class="[cardClass, 'mt-6 p-5']" :aria-label="t('report.daily')">
            <div class="flex items-center justify-between">
              <h2 class="text-sm font-semibold">{{ t('report.daily') }}</h2>
              <p class="flex gap-3 text-xs text-muted">
                <span
                  ><span class="mr-1 inline-block size-2 rounded-sm bg-primary-solid" />{{
                    t('report.created')
                  }}</span
                >
                <span
                  ><span class="mr-1 inline-block size-2 rounded-sm bg-success-solid" />{{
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
                  class="flex-1 rounded-t-sm bg-primary-solid"
                  :style="{ height: height(day.created) }"
                />
                <span
                  class="flex-1 rounded-t-sm bg-success-solid"
                  :style="{ height: height(day.resolved) }"
                />
              </li>
            </ol>
            <div class="mt-1 flex justify-between text-xs text-muted">
              <span>{{ dayLabel(report.data.value.days[0]?.date ?? from) }}</span>
              <span>{{ dayLabel(report.data.value.days.at(-1)?.date ?? to) }}</span>
            </div>
          </section>

          <EmptyState v-if="summary.created === 0" class="mt-6" :message="t('report.nothing')" />
          <div v-else class="mt-6 grid gap-6 md:grid-cols-3">
            <section :class="[cardClass, 'p-5']" :aria-label="t('report.byAssignee')">
              <h2 class="text-sm font-semibold">{{ t('report.byAssignee') }}</h2>
              <table class="mt-3 w-full text-sm">
                <thead :class="tableHeadClass">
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
  </AppPage>
</template>
