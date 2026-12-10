<script setup lang="ts">
import { computed, ref, useId } from 'vue'
import { useI18n } from 'vue-i18n'
import {
  cardClass,
  primaryButtonClass,
  quietButtonClass,
  secondaryButtonClass,
  tableHeadClass,
} from '@/shared/ui/classes'
import { useApplyAssetImport, useCheckAssetImport, type ImportResult } from './api'
import {
  decodeCsv,
  importColumns,
  importTemplate,
  MAX_IMPORT_ROWS,
  readImport,
  type ParsedImport,
} from './asset-import'

const emit = defineEmits<{ close: [] }>()

const { t } = useI18n()
const id = useId()
const parsed = ref<ParsedImport | null>(null)
const fileName = ref('')
const result = ref<ImportResult | null>(null)
const imported = ref<number | null>(null)
const check = useCheckAssetImport()
const apply = useApplyAssetImport()
const template = computed(
  () => `data:text/csv;charset=utf-8,${encodeURIComponent(importTemplate())}`,
)
const tooMany = computed(() => (parsed.value?.rows.length ?? 0) > MAX_IMPORT_ROWS)
const ready = computed(
  () =>
    parsed.value !== null &&
    result.value !== null &&
    result.value.problems.length === 0 &&
    parsed.value.rows.length > 0,
)

async function choose(event: Event) {
  const file = (event.target as HTMLInputElement).files?.[0]
  result.value = null
  imported.value = null
  check.reset()
  apply.reset()
  if (!file) {
    parsed.value = null
    return
  }
  fileName.value = file.name
  parsed.value = readImport(decodeCsv(new Uint8Array(await file.arrayBuffer())))
  const rows = parsed.value.rows
  if (parsed.value.missingColumns.length > 0 || rows.length === 0 || tooMany.value) return
  check.mutate(rows, {
    onSuccess: (checked) => {
      result.value = checked
    },
  })
}

function lineOf(row: number) {
  return parsed.value?.lines[row - 1] ?? row + 1
}

function submit() {
  if (!parsed.value || !ready.value) return
  apply.mutate(parsed.value.rows, {
    onSuccess: (applied) => {
      result.value = applied
      if (applied.problems.length === 0) {
        imported.value = applied.imported
        parsed.value = null
      }
    },
  })
}
</script>

<template>
  <section :class="[cardClass, 'space-y-4 p-5']" :aria-labelledby="`${id}-title`">
    <h2 :id="`${id}-title`" class="text-base font-semibold">{{ t('asset.import.title') }}</h2>
    <p class="text-sm text-secondary">
      {{ t('asset.import.lead', { columns: importColumns.join('、') }) }}
    </p>
    <a :href="template" download="assets.csv" :class="[quietButtonClass, 'inline-block']">
      {{ t('asset.import.template') }}
    </a>
    <div class="space-y-1">
      <label :for="`${id}-file`" class="block text-xs font-medium">
        {{ t('asset.import.file') }}
      </label>
      <input
        :id="`${id}-file`"
        type="file"
        accept=".csv,text/csv"
        class="block text-sm"
        @change="choose"
      />
    </div>
    <p v-if="imported !== null" role="status" class="text-sm text-success">
      {{ t('asset.import.done', { count: imported }) }}
    </p>
    <template v-if="parsed">
      <p v-if="parsed.missingColumns.length > 0" role="alert" class="text-sm text-danger">
        {{ t('asset.import.missingColumns', { columns: parsed.missingColumns.join('、') }) }}
      </p>
      <p v-else-if="parsed.rows.length === 0" role="alert" class="text-sm text-danger">
        {{ t('asset.import.noRows') }}
      </p>
      <p v-else-if="tooMany" role="alert" class="text-sm text-danger">
        {{ t('asset.import.tooMany', { max: MAX_IMPORT_ROWS }) }}
      </p>
      <p v-else-if="check.isPending.value" role="status" class="text-sm text-muted">
        {{ t('asset.import.checking') }}
      </p>
      <p
        v-else-if="check.isError.value || apply.isError.value"
        role="alert"
        class="text-sm text-danger"
      >
        {{ t('asset.import.failed') }}
      </p>
      <template v-else-if="result">
        <p v-if="result.problems.length === 0" role="status" class="text-sm">
          {{ t('asset.import.readyToImport', { name: fileName, count: result.rows }) }}
        </p>
        <template v-else>
          <p role="alert" class="text-sm text-danger">
            {{ t('asset.import.hasProblems', { count: result.problems.length }) }}
          </p>
          <div class="max-h-80 overflow-auto rounded-lg border border-line">
            <table class="w-full text-sm" :aria-label="t('asset.import.problemList')">
              <thead :class="tableHeadClass">
                <tr>
                  <th class="px-3 py-2 font-normal">{{ t('asset.import.line') }}</th>
                  <th class="px-3 py-2 font-normal">{{ t('asset.import.problem') }}</th>
                </tr>
              </thead>
              <tbody class="divide-y divide-line">
                <tr v-for="problem in result.problems" :key="problem.row">
                  <td class="px-3 py-2 tabular-nums">{{ lineOf(problem.row) }}</td>
                  <td class="px-3 py-2">{{ t(`asset.import.problems.${problem.problem}`) }}</td>
                </tr>
              </tbody>
            </table>
          </div>
        </template>
      </template>
    </template>
    <div class="flex gap-2">
      <button
        type="button"
        :class="primaryButtonClass"
        :disabled="!ready || apply.isPending.value"
        @click="submit"
      >
        {{ apply.isPending.value ? t('asset.import.importing') : t('asset.import.submit') }}
      </button>
      <button type="button" :class="secondaryButtonClass" @click="emit('close')">
        {{ t('asset.import.close') }}
      </button>
    </div>
  </section>
</template>
