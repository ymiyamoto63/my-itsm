<script setup lang="ts">
import { computed, ref } from 'vue'
import { useI18n } from 'vue-i18n'
import { useRoute } from 'vue-router'
import { inputClass, quietButtonClass } from '@/shared/ui/classes'
import QueryState from '@/shared/ui/QueryState.vue'
import { useMyCustomerReport } from './api'
import { currentMonth, monthPeriod } from './customer-report'
import CustomerReportTable from './CustomerReportTable.vue'
import AppPage from '@/shared/ui/AppPage.vue'

const { t } = useI18n()
const requested = useRoute().query.month
const month = ref(
  typeof requested === 'string' && /^\d{4}-\d{2}$/.test(requested)
    ? requested
    : currentMonth(new Date()),
)
const period = computed(() =>
  monthPeriod(month.value === '' ? currentMonth(new Date()) : month.value),
)
const report = useMyCustomerReport(period)

function print() {
  window.print()
}
</script>

<template>
  <AppPage :title="t('report.customer.mine.title')" :lead="t('report.customer.mine.lead')"
    ><div class="mt-6 flex flex-wrap items-end gap-3 print:hidden">
      <label class="text-sm">
        <span class="text-secondary">{{ t('report.customer.month') }}</span>
        <input v-model="month" type="month" :class="[inputClass, 'mt-1']" />
      </label>
      <button type="button" :class="quietButtonClass" @click="print">
        {{ t('report.customer.print') }}
      </button>
    </div>
    <QueryState :queries="[report]">
      <template v-if="report.data.value">
        <p class="mt-6 text-sm text-secondary">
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
  </AppPage>
</template>
