<script setup lang="ts">
import { useI18n } from 'vue-i18n'
import CsvImportPanel from '@/shared/ui/CsvImportPanel.vue'
import { useApplyCustomerImport, useCheckCustomerImport, type CustomerImportResult } from './api'
import {
  customerImportColumns,
  MAX_CUSTOMER_IMPORT_ROWS,
  readCustomerImport,
} from './customer-import'

const emit = defineEmits<{ close: [] }>()

const { t } = useI18n()
const check = useCheckCustomerImport()
const apply = useApplyCustomerImport()

function problemLabel(problem: CustomerImportResult['problems'][number]['problem']) {
  return t(`organization.import.problems.${problem}`)
}

function changes(result: CustomerImportResult) {
  return t('organization.import.changes', {
    companies: result.companies,
    organizations: result.organizations,
    invitations: result.invitations,
    memberships: result.memberships,
  })
}
</script>

<template>
  <CsvImportPanel
    :title="t('organization.import.title')"
    :lead="t('organization.import.lead', { columns: customerImportColumns.join('、') })"
    :columns="customerImportColumns"
    template-name="customers.csv"
    :max-rows="MAX_CUSTOMER_IMPORT_ROWS"
    :read="readCustomerImport"
    :check="check.mutateAsync"
    :apply="apply.mutateAsync"
    :problem-label="problemLabel"
    :failed="check.isError.value || apply.isError.value"
    @close="emit('close')"
  >
    <template #ready="{ result, fileName }">
      {{ t('organization.import.readyToImport', { name: fileName, count: result.rows }) }}
      {{ changes(result) }}
    </template>
    <template #done="{ result }">
      {{ t('organization.import.done') }}
      {{ changes(result) }}
    </template>
  </CsvImportPanel>
</template>
