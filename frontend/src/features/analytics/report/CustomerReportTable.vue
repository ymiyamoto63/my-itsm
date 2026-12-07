<script setup lang="ts">
import { computed } from 'vue'
import { useI18n } from 'vue-i18n'
import { cardClass } from '@/shared/ui/classes'
import type { CustomerReport } from './api'
import { ratingAverage, totalsOf } from './customer-report'
import { achievement } from './report-summary'

const props = defineProps<{ report: CustomerReport }>()

const { t } = useI18n()
const totals = computed(() => totalsOf(props.report))
const percent = new Intl.NumberFormat('ja-JP', { style: 'percent', maximumFractionDigits: 1 })
const average = new Intl.NumberFormat('ja-JP', { maximumFractionDigits: 2 })

function rateLabel(result: { met: number; breached: number }) {
  const rate = achievement(result)
  return rate === null ? t('report.noSla') : percent.format(rate)
}

function ratingLabel(ratings: number[]) {
  const { count, average: value } = ratingAverage(ratings)
  return value === null
    ? t('report.noRatings')
    : t('report.customer.rating', { average: average.format(value), count })
}

const cellClass = 'px-3 py-2 align-top'
import EmptyState from '@/shared/ui/EmptyState.vue'
</script>

<template>
  <div>
    <EmptyState
      v-if="report.contracts.length === 0"
      class="mt-6"
      :message="t('report.customer.noContracts')"
    />
    <template v-else>
      <div class="mt-6 grid grid-cols-2 gap-3 md:grid-cols-4">
        <div :class="[cardClass, 'p-4']" role="group" :aria-label="t('report.customer.created')">
          <p class="text-xs text-slate-500 dark:text-slate-400">
            {{ t('report.customer.created') }}
          </p>
          <p class="mt-1 text-2xl font-semibold">{{ totals.created }}</p>
        </div>
        <div :class="[cardClass, 'p-4']" role="group" :aria-label="t('report.customer.resolved')">
          <p class="text-xs text-slate-500 dark:text-slate-400">
            {{ t('report.customer.resolved') }}
          </p>
          <p class="mt-1 text-2xl font-semibold">{{ totals.resolved }}</p>
        </div>
        <div
          v-for="row in totals.sla"
          :key="row.metric"
          :class="[cardClass, 'p-4']"
          role="group"
          :aria-label="row.metric"
        >
          <p class="truncate text-xs text-slate-500 dark:text-slate-400">{{ row.metric }}</p>
          <p class="mt-1 text-2xl font-semibold">{{ rateLabel(row) }}</p>
          <p class="mt-1 text-xs text-slate-500">
            {{ t('report.slaHint', { met: row.met, breached: row.breached }) }}
          </p>
        </div>
        <div :class="[cardClass, 'p-4']" role="group" :aria-label="t('report.satisfaction')">
          <p class="text-xs text-slate-500 dark:text-slate-400">{{ t('report.satisfaction') }}</p>
          <p class="mt-1 text-lg font-semibold">{{ ratingLabel(totals.ratings) }}</p>
        </div>
      </div>
      <div :class="[cardClass, 'mt-6 overflow-x-auto']">
        <table class="w-full text-sm" :aria-label="t('report.customer.byContract')">
          <thead class="text-left text-xs text-slate-500">
            <tr>
              <th :class="[cellClass, 'font-normal']">{{ t('report.customer.service') }}</th>
              <th :class="[cellClass, 'font-normal']">{{ t('report.customer.party') }}</th>
              <th :class="[cellClass, 'font-normal']">{{ t('report.customer.plan') }}</th>
              <th :class="[cellClass, 'text-right font-normal']">
                {{ t('report.customer.created') }}
              </th>
              <th :class="[cellClass, 'text-right font-normal']">
                {{ t('report.customer.resolved') }}
              </th>
              <th :class="[cellClass, 'font-normal']">{{ t('report.sla') }}</th>
              <th :class="[cellClass, 'font-normal']">{{ t('report.satisfaction') }}</th>
            </tr>
          </thead>
          <tbody class="divide-y divide-slate-100 dark:divide-slate-800">
            <tr v-for="contract in report.contracts" :key="contract.id">
              <td :class="cellClass">{{ contract.serviceName }}</td>
              <td :class="cellClass">
                {{ contract.party.name }}
                <span class="block text-xs text-slate-500">
                  {{ t(`report.customer.kinds.${contract.party.kind}`) }}
                </span>
              </td>
              <td :class="cellClass">{{ contract.planName }}</td>
              <td :class="[cellClass, 'text-right tabular-nums']">{{ contract.created }}</td>
              <td :class="[cellClass, 'text-right tabular-nums']">{{ contract.resolved }}</td>
              <td :class="cellClass">
                <ul class="space-y-1">
                  <li v-for="row in contract.sla" :key="row.metric" class="whitespace-nowrap">
                    {{ row.metric }}: {{ rateLabel(row) }}
                  </li>
                </ul>
              </td>
              <td :class="[cellClass, 'whitespace-nowrap']">{{ ratingLabel(contract.ratings) }}</td>
            </tr>
          </tbody>
        </table>
      </div>
    </template>
  </div>
</template>
