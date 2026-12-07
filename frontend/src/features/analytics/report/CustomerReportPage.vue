<script setup lang="ts">
import { computed, ref, watch } from 'vue'
import { useI18n } from 'vue-i18n'
import { useCustomerScopes } from '@/features/platform/it-service'
import { inlineInputClass, inputClass, quietButtonClass } from '@/shared/ui/classes'
import EmptyState from '@/shared/ui/EmptyState.vue'
import QueryState from '@/shared/ui/QueryState.vue'
import { useCustomerReport } from './api'
import { currentMonth, monthPeriod } from './customer-report'
import CustomerReportTable from './CustomerReportTable.vue'
import AppPage from '@/shared/ui/AppPage.vue'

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
  <AppPage :title="t('report.customer.title')" :lead="t('report.customer.lead')"
    ><QueryState :queries="[scopes]">
      <EmptyState
        v-if="companies.length === 0"
        class="mt-6"
        :message="t('report.customer.noCompanies')"
      />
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
  </AppPage>
</template>
