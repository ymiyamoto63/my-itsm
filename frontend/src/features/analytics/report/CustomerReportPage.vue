<script setup lang="ts">
import { computed, ref, watch } from 'vue'
import { useI18n } from 'vue-i18n'
import { useCustomerScopes } from '@/features/platform/it-service'
import {
  emptyStateClass,
  inlineInputClass,
  inputClass,
  quietButtonClass,
} from '@/shared/ui/classes'
import QueryState from '@/shared/ui/QueryState.vue'
import { useCustomerReport } from './api'
import { currentMonth, monthPeriod } from './customer-report'
import CustomerReportTable from './CustomerReportTable.vue'

const { t } = useI18n()
const scopes = useCustomerScopes()
const companies = computed(() =>
  (scopes.data.value ?? []).filter((scope) => scope.kind === 'COMPANY'),
)
const companyId = ref('')
const month = ref(currentMonth(new Date()))

watch(
  companies,
  (loaded) => {
    if (companyId.value === '' && loaded.length > 0) {
      companyId.value = loaded[0]?.id ?? ''
    }
  },
  { immediate: true },
)

const query = computed(() =>
  companyId.value === '' || month.value === ''
    ? null
    : { companyId: companyId.value, ...monthPeriod(month.value) },
)
const report = useCustomerReport(query)

function print() {
  window.print()
}
</script>

<template>
  <section class="mx-auto max-w-5xl px-6 py-8">
    <h1 class="text-xl font-semibold">{{ t('report.customer.title') }}</h1>
    <p class="mt-1 text-sm text-slate-500 dark:text-slate-400">{{ t('report.customer.lead') }}</p>

    <QueryState :queries="[scopes]">
      <p v-if="companies.length === 0" :class="emptyStateClass">
        {{ t('report.customer.noCompanies') }}
      </p>
      <template v-else>
        <div class="mt-6 flex flex-wrap items-end gap-3 print:hidden">
          <label class="text-sm">
            <span class="text-slate-600 dark:text-slate-300">{{
              t('report.customer.company')
            }}</span>
            <select v-model="companyId" :class="[inlineInputClass, 'mt-1 block w-56']">
              <option v-for="company in companies" :key="company.id" :value="company.id">
                {{ company.name }}
              </option>
            </select>
          </label>
          <label class="text-sm">
            <span class="text-slate-600 dark:text-slate-300">{{ t('report.customer.month') }}</span>
            <input v-model="month" type="month" :class="[inputClass, 'mt-1']" />
          </label>
          <button type="button" :class="quietButtonClass" @click="print">
            {{ t('report.customer.print') }}
          </button>
        </div>
        <QueryState v-if="query" :queries="[report]">
          <template v-if="report.data.value">
            <p class="mt-6 text-sm text-slate-600 dark:text-slate-300">
              {{
                t('report.customer.period', {
                  company: companies.find((company) => company.id === companyId)?.name ?? '',
                  from: report.data.value.from,
                  to: report.data.value.to,
                })
              }}
            </p>
            <CustomerReportTable :report="report.data.value" />
          </template>
        </QueryState>
      </template>
    </QueryState>
  </section>
</template>
