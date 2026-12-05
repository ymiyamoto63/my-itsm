<script setup lang="ts">
import { computed, ref, watch } from 'vue'
import { useI18n } from 'vue-i18n'
import { useRouter } from 'vue-router'
import { useSupportDesks } from '@/features/platform/support-desk'
import { cardClass, emptyStateClass, inputClass } from '@/shared/ui/classes'
import QueryState from '@/shared/ui/QueryState.vue'
import { REPORTED_REQUESTS, useWorkReport } from './api'
import { formatDuration, localDate, monthStart, periodIsValid } from './work-time'

const props = defineProps<{ supportDeskKey?: string }>()

const { t } = useI18n()
const router = useRouter()
const supportDesks = useSupportDesks()
const now = new Date()
const from = ref(monthStart(now))
const to = ref(localDate(now))

watch(
  () => supportDesks.data.value,
  async (all) => {
    const first = all?.[0]
    if ((props.supportDeskKey ?? '') === '' && first !== undefined) {
      await router.replace({ name: 'work-report', params: { supportDeskKey: first.key } })
    }
  },
  { immediate: true },
)

const validPeriod = computed(() => periodIsValid(from.value, to.value))
const report = useWorkReport(() =>
  props.supportDeskKey && validPeriod.value
    ? { supportDeskKey: props.supportDeskKey, from: from.value, to: to.value }
    : null,
)
</script>

<template>
  <section class="mx-auto max-w-4xl px-6 py-10">
    <h1 class="text-2xl font-bold">{{ t('workLog.title') }}</h1>
    <p class="mt-1 text-sm text-slate-500 dark:text-slate-400">{{ t('workLog.lead') }}</p>

    <QueryState :queries="[supportDesks]">
      <nav
        :aria-label="t('workLog.supportDesks')"
        class="mt-6 flex flex-wrap gap-1 border-b border-slate-200 dark:border-slate-800"
      >
        <RouterLink
          v-for="supportDesk in supportDesks.data.value"
          :key="supportDesk.key"
          :to="{ name: 'work-report', params: { supportDeskKey: supportDesk.key } }"
          :aria-current="supportDesk.key === props.supportDeskKey ? 'page' : undefined"
          class="-mb-px border-b-2 px-3 py-2 text-sm font-medium transition"
          :class="
            supportDesk.key === props.supportDeskKey
              ? 'border-brand-600 text-brand-700 dark:text-brand-100'
              : 'border-transparent text-slate-500 hover:text-slate-700 dark:text-slate-400'
          "
        >
          {{ supportDesk.name }}
        </RouterLink>
      </nav>

      <div class="mt-6 flex flex-wrap items-end gap-3">
        <label class="text-sm">
          <span class="text-slate-600 dark:text-slate-300">{{ t('workLog.from') }}</span>
          <input v-model="from" type="date" :class="[inputClass, 'mt-1']" />
        </label>
        <label class="text-sm">
          <span class="text-slate-600 dark:text-slate-300">{{ t('workLog.to') }}</span>
          <input v-model="to" type="date" :class="[inputClass, 'mt-1']" />
        </label>
      </div>
      <p v-if="!validPeriod" role="alert" class="mt-3 text-sm text-red-600">
        {{ t('workLog.invalidPeriod') }}
      </p>

      <QueryState v-if="supportDeskKey && validPeriod" :queries="[report]">
        <template v-if="report.data.value">
          <div :class="[cardClass, 'mt-6 p-4']" role="group" :aria-label="t('workLog.total')">
            <p class="text-xs text-slate-500 dark:text-slate-400">{{ t('workLog.total') }}</p>
            <p class="mt-1 text-2xl font-semibold">
              {{ formatDuration(report.data.value.totalMinutes) }}
            </p>
          </div>
          <p v-if="report.data.value.people.length === 0" :class="emptyStateClass">
            {{ t('workLog.none') }}
          </p>
          <div v-else class="mt-6 grid gap-6 md:grid-cols-2">
            <section :class="[cardClass, 'p-4']" aria-labelledby="work-by-person">
              <h2 id="work-by-person" class="text-sm font-semibold">{{ t('workLog.byPerson') }}</h2>
              <table class="mt-2 w-full text-sm">
                <thead class="text-left text-xs text-slate-500 dark:text-slate-400">
                  <tr>
                    <th class="py-1 font-medium">{{ t('workLog.person') }}</th>
                    <th class="py-1 text-right font-medium">{{ t('workLog.duration') }}</th>
                    <th class="py-1 text-right font-medium">{{ t('workLog.entries') }}</th>
                  </tr>
                </thead>
                <tbody class="divide-y divide-slate-200 dark:divide-slate-800">
                  <tr v-for="row in report.data.value.people" :key="row.person.id">
                    <td class="py-1.5">{{ row.person.displayName }}</td>
                    <td class="py-1.5 text-right">{{ formatDuration(row.minutes) }}</td>
                    <td class="py-1.5 text-right">{{ row.entries }}</td>
                  </tr>
                </tbody>
              </table>
            </section>
            <section :class="[cardClass, 'p-4']" aria-labelledby="work-by-request">
              <h2 id="work-by-request" class="text-sm font-semibold">
                {{ t('workLog.byRequest', { count: REPORTED_REQUESTS }) }}
              </h2>
              <table class="mt-2 w-full text-sm">
                <thead class="text-left text-xs text-slate-500 dark:text-slate-400">
                  <tr>
                    <th class="py-1 font-medium">{{ t('workLog.request') }}</th>
                    <th class="py-1 text-right font-medium">{{ t('workLog.duration') }}</th>
                  </tr>
                </thead>
                <tbody class="divide-y divide-slate-200 dark:divide-slate-800">
                  <tr v-for="row in report.data.value.requests" :key="row.key">
                    <td class="py-1.5">
                      <RouterLink
                        :to="{ name: 'queue-request', params: { requestKey: row.key } }"
                        class="text-brand-700 hover:underline dark:text-brand-100"
                      >
                        {{ row.key }} {{ row.summary }}
                      </RouterLink>
                    </td>
                    <td class="py-1.5 text-right">{{ formatDuration(row.minutes) }}</td>
                  </tr>
                </tbody>
              </table>
            </section>
          </div>
        </template>
      </QueryState>
    </QueryState>
  </section>
</template>
