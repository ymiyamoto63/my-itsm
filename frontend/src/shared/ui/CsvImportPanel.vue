<script setup lang="ts" generic="Row, Result extends CsvImportOutcome">
import { computed, ref, shallowRef, useId, watch } from 'vue'
import { useI18n } from 'vue-i18n'
import { csvTemplate, decodeCsv } from '@/shared/csv/csv'
import {
  cardClass,
  primaryButtonClass,
  quietButtonClass,
  secondaryButtonClass,
  tableHeadClass,
} from '@/shared/ui/classes'
import type { CsvImportOutcome, ParsedCsvImport } from './csv-import'

const props = defineProps<{
  title: string
  lead: string
  columns: readonly string[]
  templateName: string
  maxRows: number
  failed: boolean
  read: (text: string) => ParsedCsvImport<Row>
  check: (rows: Row[]) => Promise<Result>
  apply: (rows: Row[]) => Promise<Result>
  problemLabel: (problem: Result['problems'][number]['problem']) => string
  revision?: number
}>()

const emit = defineEmits<{ close: [] }>()

defineSlots<{
  mapping?(props: { rows: Row[] }): unknown
  ready(props: { result: Result; fileName: string }): unknown
  done(props: { result: Result }): unknown
}>()

const { t } = useI18n()
const id = useId()
const parsed = shallowRef<ParsedCsvImport<Row> | null>(null)
const fileName = ref('')
const result = shallowRef<{ current: Result } | null>(null)
const done = shallowRef<{ current: Result } | null>(null)
const checking = ref(false)
const applying = ref(false)
const template = computed(
  () => `data:text/csv;charset=utf-8,${encodeURIComponent(csvTemplate(props.columns))}`,
)
const tooMany = computed(() => (parsed.value?.rows.length ?? 0) > props.maxRows)
const ready = computed(
  () =>
    parsed.value !== null &&
    result.value !== null &&
    result.value.current.problems.length === 0 &&
    parsed.value.rows.length > 0,
)

async function choose(event: Event) {
  const file = (event.target as HTMLInputElement).files?.[0]
  result.value = null
  done.value = null
  if (!file) {
    parsed.value = null
    return
  }
  fileName.value = file.name
  parsed.value = props.read(decodeCsv(new Uint8Array(await file.arrayBuffer())))
  await runCheck()
}

const readable = computed(
  () =>
    parsed.value !== null &&
    parsed.value.missingColumns.length === 0 &&
    parsed.value.rows.length > 0 &&
    !tooMany.value,
)

async function runCheck() {
  const read = parsed.value
  if (read === null || !readable.value) return
  checking.value = true
  try {
    result.value = { current: await props.check(read.rows) }
  } catch {
    result.value = null
  } finally {
    checking.value = false
  }
}

watch(
  () => props.revision,
  async () => {
    result.value = null
    await runCheck()
  },
)

function lineOf(row: number) {
  return parsed.value?.lines[row - 1] ?? row + 1
}

async function submit() {
  if (!parsed.value || !ready.value) return
  applying.value = true
  try {
    const applied = await props.apply(parsed.value.rows)
    result.value = { current: applied }
    if (applied.problems.length === 0) {
      done.value = { current: applied }
      parsed.value = null
    }
  } catch {
    done.value = null
  } finally {
    applying.value = false
  }
}
</script>

<template>
  <section :class="[cardClass, 'space-y-4 p-5']" :aria-labelledby="`${id}-title`">
    <h2 :id="`${id}-title`" class="text-base font-semibold">{{ title }}</h2>
    <p class="text-sm text-secondary">{{ lead }}</p>
    <a :href="template" :download="templateName" :class="[quietButtonClass, 'inline-block']">
      {{ t('csvImport.template') }}
    </a>
    <div class="space-y-1">
      <label :for="`${id}-file`" class="block text-xs font-medium">
        {{ t('csvImport.file') }}
      </label>
      <input
        :id="`${id}-file`"
        type="file"
        accept=".csv,text/csv"
        class="block text-sm"
        @change="choose"
      />
    </div>
    <slot v-if="parsed && readable" name="mapping" :rows="parsed.rows" />
    <p v-if="done" role="status" class="text-sm text-success">
      <slot name="done" :result="done.current" />
    </p>
    <template v-if="parsed">
      <p v-if="parsed.missingColumns.length > 0" role="alert" class="text-sm text-danger">
        {{ t('csvImport.missingColumns', { columns: parsed.missingColumns.join('、') }) }}
      </p>
      <p v-else-if="parsed.rows.length === 0" role="alert" class="text-sm text-danger">
        {{ t('csvImport.noRows') }}
      </p>
      <p v-else-if="tooMany" role="alert" class="text-sm text-danger">
        {{ t('csvImport.tooMany', { max: maxRows }) }}
      </p>
      <p v-else-if="checking" role="status" class="text-sm text-muted">
        {{ t('csvImport.checking') }}
      </p>
      <p v-else-if="failed" role="alert" class="text-sm text-danger">
        {{ t('csvImport.failed') }}
      </p>
      <template v-else-if="result">
        <p v-if="result.current.problems.length === 0" role="status" class="text-sm">
          <slot name="ready" :result="result.current" :file-name="fileName" />
        </p>
        <template v-else>
          <p role="alert" class="text-sm text-danger">
            {{ t('csvImport.hasProblems', { count: result.current.problems.length }) }}
          </p>
          <div class="max-h-80 overflow-auto rounded-lg border border-line">
            <table class="w-full text-sm" :aria-label="t('csvImport.problemList')">
              <thead :class="tableHeadClass">
                <tr>
                  <th class="px-3 py-2 font-normal">{{ t('csvImport.line') }}</th>
                  <th class="px-3 py-2 font-normal">{{ t('csvImport.problem') }}</th>
                </tr>
              </thead>
              <tbody class="divide-y divide-line">
                <tr v-for="problem in result.current.problems" :key="problem.row">
                  <td class="px-3 py-2 tabular-nums">{{ lineOf(problem.row) }}</td>
                  <td class="px-3 py-2">{{ problemLabel(problem.problem) }}</td>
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
        :disabled="!ready || applying"
        @click="submit"
      >
        {{ applying ? t('csvImport.importing') : t('csvImport.submit') }}
      </button>
      <button type="button" :class="secondaryButtonClass" @click="emit('close')">
        {{ t('csvImport.close') }}
      </button>
    </div>
  </section>
</template>
