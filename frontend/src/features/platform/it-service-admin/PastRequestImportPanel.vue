<script setup lang="ts">
import { reactive, ref, useId } from 'vue'
import { useI18n } from 'vue-i18n'
import CsvImportPanel from '@/shared/ui/CsvImportPanel.vue'
import { inputClass, tableHeadClass } from '@/shared/ui/classes'
import { priorities, type Priority } from '@/features/service-desk/request'
import {
  useApplyPastRequestImport,
  useCheckPastRequestImport,
  type PastRequestImportResult,
} from './past-request-import-api'
import {
  distinctValues,
  guessPriority,
  guessRequestType,
  MAX_PAST_REQUEST_IMPORT_ROWS,
  pastRequestImportColumns,
  readPastRequestImport,
  toImportRows,
  type PastRequestCsvRow,
  type RequestTypeChoice,
} from './past-request-import'

const props = defineProps<{ itServiceKey: string; requestTypes: RequestTypeChoice[] }>()

const { t } = useI18n()
const id = useId()
const check = useCheckPastRequestImport(() => props.itServiceKey)
const apply = useApplyPastRequestImport(() => props.itServiceKey)
const typeOf = reactive<Record<string, string | null>>({})
const priorityOf = reactive<Record<string, Priority>>({})
const revision = ref(0)
const panelKey = ref(0)

function priorityLabels() {
  return Object.fromEntries(
    priorities.map((priority) => [priority, t(`request.priority.${priority}`)]),
  ) as Record<Priority, string>
}

function rowsToSend(rows: PastRequestCsvRow[]) {
  for (const value of distinctValues(rows, 'requestType')) {
    if (!(value in typeOf)) typeOf[value] = guessRequestType(value, props.requestTypes)
  }
  for (const value of distinctValues(rows, 'priority')) {
    if (!(value in priorityOf)) priorityOf[value] = guessPriority(value, priorityLabels())
  }
  return toImportRows(rows, typeOf, priorityOf)
}

function checkRows(rows: PastRequestCsvRow[]) {
  return check.mutateAsync(rowsToSend(rows))
}

function applyRows(rows: PastRequestCsvRow[]) {
  return apply.mutateAsync(rowsToSend(rows))
}

function remap() {
  revision.value += 1
}

function problemLabel(problem: PastRequestImportResult['problems'][number]['problem']) {
  return t(`itServiceAdmin.pastRequests.problems.${problem}`)
}

function close() {
  panelKey.value += 1
}
</script>

<template>
  <CsvImportPanel
    :key="panelKey"
    :title="t('itServiceAdmin.pastRequests.title')"
    :lead="t('itServiceAdmin.pastRequests.lead', { columns: pastRequestImportColumns.join('、') })"
    :columns="pastRequestImportColumns"
    template-name="past-requests.csv"
    :max-rows="MAX_PAST_REQUEST_IMPORT_ROWS"
    :read="readPastRequestImport"
    :check="checkRows"
    :apply="applyRows"
    :problem-label="problemLabel"
    :failed="check.isError.value || apply.isError.value"
    :revision="revision"
    @close="close"
  >
    <template #mapping="{ rows }">
      <div
        v-if="
          distinctValues(rows, 'requestType').length > 0 ||
          distinctValues(rows, 'priority').length > 0
        "
        class="space-y-3"
      >
        <p class="text-sm text-secondary">{{ t('itServiceAdmin.pastRequests.mappingLead') }}</p>
        <table
          v-if="distinctValues(rows, 'requestType').length > 0"
          class="w-full text-sm"
          :aria-label="t('itServiceAdmin.pastRequests.requestTypeMapping')"
        >
          <thead :class="tableHeadClass">
            <tr>
              <th class="px-3 py-2 font-normal">
                {{ t('itServiceAdmin.pastRequests.columnRequestType') }}
              </th>
              <th class="px-3 py-2 font-normal">
                {{ t('itServiceAdmin.pastRequests.inThisService') }}
              </th>
            </tr>
          </thead>
          <tbody class="divide-y divide-line">
            <tr v-for="(value, index) in distinctValues(rows, 'requestType')" :key="value">
              <th scope="row" class="px-3 py-2 text-left font-normal">
                <label :for="`${id}-type-${index}`">{{ value }}</label>
              </th>
              <td class="px-3 py-2">
                <select
                  :id="`${id}-type-${index}`"
                  v-model="typeOf[value]"
                  :class="inputClass"
                  @change="remap"
                >
                  <option :value="null">
                    {{ t('itServiceAdmin.pastRequests.noRequestType') }}
                  </option>
                  <option v-for="type in requestTypes" :key="type.id" :value="type.id">
                    {{ type.name }}
                  </option>
                </select>
              </td>
            </tr>
          </tbody>
        </table>
        <table
          v-if="distinctValues(rows, 'priority').length > 0"
          class="w-full text-sm"
          :aria-label="t('itServiceAdmin.pastRequests.priorityMapping')"
        >
          <thead :class="tableHeadClass">
            <tr>
              <th class="px-3 py-2 font-normal">
                {{ t('itServiceAdmin.pastRequests.columnPriority') }}
              </th>
              <th class="px-3 py-2 font-normal">
                {{ t('itServiceAdmin.pastRequests.inThisService') }}
              </th>
            </tr>
          </thead>
          <tbody class="divide-y divide-line">
            <tr v-for="(value, index) in distinctValues(rows, 'priority')" :key="value">
              <th scope="row" class="px-3 py-2 text-left font-normal">
                <label :for="`${id}-priority-${index}`">{{ value }}</label>
              </th>
              <td class="px-3 py-2">
                <select
                  :id="`${id}-priority-${index}`"
                  v-model="priorityOf[value]"
                  :class="inputClass"
                  @change="remap"
                >
                  <option v-for="priority in priorities" :key="priority" :value="priority">
                    {{ t(`request.priority.${priority}`) }}
                  </option>
                </select>
              </td>
            </tr>
          </tbody>
        </table>
      </div>
    </template>
    <template #ready="{ result, fileName }">
      {{ t('itServiceAdmin.pastRequests.readyToImport', { name: fileName, count: result.rows }) }}
    </template>
    <template #done="{ result }">
      {{ t('itServiceAdmin.pastRequests.done', { count: result.rows }) }}
    </template>
  </CsvImportPanel>
</template>
