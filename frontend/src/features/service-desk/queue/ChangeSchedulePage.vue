<script setup lang="ts">
import { computed, ref } from 'vue'
import { useI18n } from 'vue-i18n'
import {
  RiskBadge,
  StatusBadge,
  useChangeSchedule,
  type ScheduledChange,
} from '@/features/service-desk/request'
import { cardClass, emptyStateClass, secondaryButtonClass } from '@/shared/ui/classes'
import QueryState from '@/shared/ui/QueryState.vue'
import { addDays, dayOf, scheduleWindow, SCHEDULE_DAYS, startOfDay } from './change-window'

const { t } = useI18n()

const first = ref(startOfDay(new Date()))
const window = computed(() => scheduleWindow(first.value))
const schedule = useChangeSchedule(window)

const dateFormat = new Intl.DateTimeFormat('ja-JP', {
  month: 'long',
  day: 'numeric',
  weekday: 'short',
})
const timeFormat = new Intl.DateTimeFormat('ja-JP', {
  month: 'numeric',
  day: 'numeric',
  hour: '2-digit',
  minute: '2-digit',
})

const days = computed(() => {
  const groups = new Map<number, ScheduledChange[]>()
  for (const change of schedule.data.value ?? []) {
    const changePlan = change.request.changePlan
    if (changePlan === null) continue
    const day = dayOf(changePlan.start, first.value).getTime()
    groups.set(day, [...(groups.get(day) ?? []), change])
  }
  return [...groups.entries()].map(([day, changes]) => ({
    label: dateFormat.format(new Date(day)),
    changes,
  }))
})

const range = computed(() =>
  t('queue.schedule.range', {
    from: dateFormat.format(first.value),
    to: dateFormat.format(addDays(first.value, SCHEDULE_DAYS - 1)),
  }),
)

function move(days: number) {
  first.value = addDays(first.value, days)
}
</script>

<template>
  <section class="mx-auto max-w-4xl px-6 py-8">
    <h1 class="text-xl font-semibold">{{ t('queue.schedule.title') }}</h1>
    <p class="mt-1 text-sm text-slate-500 dark:text-slate-400">{{ t('queue.schedule.lead') }}</p>

    <div class="mt-6 flex flex-wrap items-center gap-2">
      <button type="button" :class="secondaryButtonClass" @click="move(-SCHEDULE_DAYS)">
        ← {{ t('queue.schedule.previous') }}
      </button>
      <button type="button" :class="secondaryButtonClass" @click="first = startOfDay(new Date())">
        {{ t('queue.schedule.today') }}
      </button>
      <button type="button" :class="secondaryButtonClass" @click="move(SCHEDULE_DAYS)">
        {{ t('queue.schedule.next') }} →
      </button>
      <span class="ml-auto text-sm font-medium" aria-live="polite">{{ range }}</span>
    </div>

    <QueryState :queries="[schedule]">
      <p v-if="days.length === 0" :class="emptyStateClass">{{ t('queue.schedule.empty') }}</p>
      <div v-else class="mt-6 space-y-6">
        <section
          v-for="day in days"
          :key="day.label"
          :aria-label="t('queue.schedule.day', { date: day.label })"
        >
          <h2 class="mb-2 text-sm font-semibold text-slate-600 dark:text-slate-300">
            {{ day.label }}
          </h2>
          <ul :class="[cardClass, 'divide-y divide-slate-100 dark:divide-slate-800']">
            <li v-for="change in day.changes" :key="change.request.key" class="space-y-1 p-4">
              <div class="flex flex-wrap items-center gap-2">
                <span class="font-mono text-xs text-slate-500">
                  {{ timeFormat.format(new Date(change.request.changePlan?.start ?? '')) }}
                  〜
                  {{ timeFormat.format(new Date(change.request.changePlan?.end ?? '')) }}
                </span>
                <RiskBadge
                  v-if="change.request.changePlan"
                  :risk="change.request.changePlan.risk"
                />
                <StatusBadge :status="change.request.status" />
              </div>
              <RouterLink
                :to="`/queue/${change.request.key}`"
                class="block text-sm font-medium hover:underline"
              >
                <span class="font-mono text-xs text-slate-500">{{ change.request.key }}</span>
                {{ change.request.summary }}
              </RouterLink>
              <p
                v-if="change.overlaps.length > 0"
                class="text-xs font-medium text-amber-700 dark:text-amber-300"
              >
                ⚠ {{ t('queue.schedule.overlaps', { keys: change.overlaps.join('、') }) }}
              </p>
            </li>
          </ul>
        </section>
      </div>
    </QueryState>
  </section>
</template>
