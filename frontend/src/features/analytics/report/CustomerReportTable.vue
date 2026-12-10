<script setup lang="ts">
import { computed } from 'vue'
import { useI18n } from 'vue-i18n'
import { cardClass, tableHeadClass } from '@/shared/ui/classes'
import type { CustomerReport } from './api'
import { ratingAverage, totalsOf } from './customer-report'
import { achievement } from './report-summary'
import EmptyState from '@/shared/ui/EmptyState.vue'
import ReportValue from './ReportValue.vue'

const props = defineProps<{ report: CustomerReport }>()

const { t } = useI18n()
const totals = computed(() => totalsOf(props.report))
const percent = new Intl.NumberFormat('ja-JP', { style: 'percent', maximumFractionDigits: 1 })
const average = new Intl.NumberFormat('ja-JP', { maximumFractionDigits: 2 })
const availabilityPercent = new Intl.NumberFormat('ja-JP', {
  minimumFractionDigits: 1,
  maximumFractionDigits: 3,
})

type Availability = NonNullable<CustomerReport['contracts'][number]['availability']>

function targetLabel(availability: Availability) {
  if (availability.target === null) return t('report.customer.availability.noTarget')
  const target = availabilityPercent.format(availability.target)
  return availability.met === true
    ? t('report.customer.availability.met', { target })
    : t('report.customer.availability.missed', { target })
}

function rateLabel(result: { met: number; breached: number }) {
  const rate = achievement(result)
  return rate === null ? null : percent.format(rate)
}

function ratingLabel(ratings: number[]) {
  const { count, average: value } = ratingAverage(ratings)
  return value === null
    ? t('report.noRatings')
    : t('report.customer.rating', { average: average.format(value), count })
}

const cellClass = 'px-3 py-2 align-top'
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
          <p class="text-xs text-muted">
            {{ t('report.customer.created') }}
          </p>
          <p class="mt-1 text-2xl font-semibold">{{ totals.created }}</p>
        </div>
        <div :class="[cardClass, 'p-4']" role="group" :aria-label="t('report.customer.resolved')">
          <p class="text-xs text-muted">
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
          <p class="truncate text-xs text-muted">{{ row.metric }}</p>
          <p class="mt-1 text-2xl font-semibold">
            <ReportValue :value="rateLabel(row)" :empty="t('report.noSla')" />
          </p>
          <p class="mt-1 text-xs text-muted">
            {{ t('report.slaHint', { met: row.met, breached: row.breached }) }}
          </p>
        </div>
        <div
          v-if="totals.availability.met + totals.availability.missed > 0"
          :class="[cardClass, 'p-4']"
          role="group"
          :aria-label="t('report.customer.availability.targets')"
        >
          <p class="text-xs text-muted">{{ t('report.customer.availability.targets') }}</p>
          <p class="mt-1 text-2xl font-semibold">
            {{
              t('report.customer.availability.metCount', {
                met: totals.availability.met,
                total: totals.availability.met + totals.availability.missed,
              })
            }}
          </p>
        </div>
        <div :class="[cardClass, 'p-4']" role="group" :aria-label="t('report.satisfaction')">
          <p class="text-xs text-muted">{{ t('report.satisfaction') }}</p>
          <p class="mt-1 text-lg font-semibold">{{ ratingLabel(totals.ratings) }}</p>
        </div>
      </div>
      <div :class="[cardClass, 'mt-6 overflow-x-auto']">
        <table class="w-full text-sm" :aria-label="t('report.customer.byContract')">
          <thead :class="tableHeadClass">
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
              <th :class="[cellClass, 'font-normal']">
                {{ t('report.customer.availability.title') }}
              </th>
              <th :class="[cellClass, 'font-normal']">{{ t('report.sla') }}</th>
              <th :class="[cellClass, 'font-normal']">{{ t('report.satisfaction') }}</th>
            </tr>
          </thead>
          <tbody class="divide-y divide-line">
            <tr v-for="contract in report.contracts" :key="contract.id">
              <td :class="cellClass">{{ contract.serviceName }}</td>
              <td :class="cellClass">
                {{ contract.party.name }}
                <span class="block text-xs text-muted">
                  {{ t(`report.customer.kinds.${contract.party.kind}`) }}
                </span>
              </td>
              <td :class="cellClass">{{ contract.planName }}</td>
              <td :class="[cellClass, 'text-right tabular-nums']">{{ contract.created }}</td>
              <td :class="[cellClass, 'text-right tabular-nums']">{{ contract.resolved }}</td>
              <td :class="[cellClass, 'whitespace-nowrap']">
                <template v-if="contract.availability">
                  <span class="tabular-nums">
                    {{ availabilityPercent.format(contract.availability.percent) }}%
                  </span>
                  <span
                    :class="[
                      'block text-xs',
                      contract.availability.met === false ? 'text-danger' : 'text-muted',
                    ]"
                  >
                    {{ targetLabel(contract.availability) }}
                  </span>
                  <span class="block text-xs text-muted">
                    {{
                      t('report.customer.availability.downtime', {
                        minutes: contract.availability.downtimeMinutes,
                      })
                    }}
                  </span>
                </template>
                <template v-else>—</template>
              </td>
              <td :class="cellClass">
                <ul class="space-y-1">
                  <li v-for="row in contract.sla" :key="row.metric" class="whitespace-nowrap">
                    {{ row.metric }}: {{ rateLabel(row) ?? '—' }}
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
