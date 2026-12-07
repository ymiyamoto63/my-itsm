<script setup lang="ts">
import { useI18n } from 'vue-i18n'
import { useProblemRecord } from './api'

const props = defineProps<{ problemKey: string }>()

const { t } = useI18n()
const record = useProblemRecord(() => props.problemKey)
</script>

<template>
  <div
    v-if="record.data.value && record.data.value.workaround !== ''"
    role="note"
    class="space-y-1 rounded-md bg-sunken/60 p-3 text-sm"
    :aria-label="t('problem.workaround.title', { key: problemKey })"
  >
    <p class="flex items-center gap-2 text-xs font-medium">
      {{ t('problem.workaround.title', { key: problemKey }) }}
      <span
        v-if="record.data.value.knownError"
        class="rounded bg-warning-soft px-1.5 py-0.5 text-warning-strong"
      >
        {{ t('problem.workaround.knownError') }}
      </span>
    </p>
    <p class="whitespace-pre-wrap">{{ record.data.value.workaround }}</p>
  </div>
</template>
