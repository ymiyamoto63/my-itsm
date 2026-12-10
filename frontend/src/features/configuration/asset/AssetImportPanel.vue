<script setup lang="ts">
import { useI18n } from 'vue-i18n'
import CsvImportPanel from '@/shared/ui/CsvImportPanel.vue'
import { useApplyAssetImport, useCheckAssetImport, type ImportResult } from './api'
import { importColumns, MAX_IMPORT_ROWS, readImport } from './asset-import'

const emit = defineEmits<{ close: [] }>()

const { t } = useI18n()
const check = useCheckAssetImport()
const apply = useApplyAssetImport()

function problemLabel(problem: ImportResult['problems'][number]['problem']) {
  return t(`asset.import.problems.${problem}`)
}
</script>

<template>
  <CsvImportPanel
    :title="t('asset.import.title')"
    :lead="t('asset.import.lead', { columns: importColumns.join('、') })"
    :columns="importColumns"
    template-name="assets.csv"
    :max-rows="MAX_IMPORT_ROWS"
    :read="readImport"
    :check="check.mutateAsync"
    :apply="apply.mutateAsync"
    :problem-label="problemLabel"
    :failed="check.isError.value || apply.isError.value"
    @close="emit('close')"
  >
    <template #ready="{ result, fileName }">
      {{ t('asset.import.readyToImport', { name: fileName, count: result.rows }) }}
    </template>
    <template #done="{ result }">
      {{ t('asset.import.done', { count: result.imported }) }}
    </template>
  </CsvImportPanel>
</template>
