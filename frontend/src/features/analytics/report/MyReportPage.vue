<script setup lang="ts">
import { computed, ref } from 'vue'
import { useI18n } from 'vue-i18n'
import { inputClass, quietButtonClass } from '@/shared/ui/classes'
import QueryState from '@/shared/ui/QueryState.vue'
import { useMyCustomerReport } from './api'
import { currentMonth, monthPeriod } from './customer-report'
import CustomerReportTable from './CustomerReportTable.vue'

const { t } = useI18n()
const month = ref(currentMonth(new Date()))
const period = computed(() =>
  monthPeriod(month.value === '' ? currentMonth(new Date()) : month.value),
)
const report = useMyCustomerReport(period)

function print() {
  window.print()
}
</script>

<template>
  <section class="mx-auto max-w-5xl px-6 py-8">
    <h1 class="text-xl font-semibold">{{ t('report.customer.mine.title') }}</h1>
    <p class="mt-1 text-sm text-slate-500 dark:text-slate-400">
      {{ t('report.customer.mine.lead') }}
    </p>
    <div class="mt-6 flex flex-wrap items-end gap-3 print:hidden">
      <label class="text-sm">
        <span class="text-slate-600 dark:text-slate-300">{{ t('report.customer.month') }}</span>
        <input v-model="month" type="month" :class="[inputClass, 'mt-1']" />
      </label>
      <button type="button" :class="quietButtonClass" @click="print">
        {{ t('report.customer.print') }}
      </button>
    </div>
    <QueryState :queries="[report]">
      <template v-if="report.data.value">
        <p class="mt-6 text-sm text-slate-600 dark:text-slate-300">
          {{
            t('report.customer.mine.period', {
              from: report.data.value.from,
              to: report.data.value.to,
            })
          }}
        </p>
        <CustomerReportTable :report="report.data.value" />
      </template>
    </QueryState>
  </section>
</template>
