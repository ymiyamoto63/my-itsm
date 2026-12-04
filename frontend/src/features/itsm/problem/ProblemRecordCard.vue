<script setup lang="ts">
import { computed, ref, watch } from 'vue'
import { useI18n } from 'vue-i18n'
import { cardClass, inputClass, primaryButtonClass } from '@/shared/ui/classes'
import { PROBLEM_RECORD_LIMIT, useProblemRecord, useSaveProblemRecord } from './api'

const props = defineProps<{
  problemKey: string
  changes: { key: string; label: string }[]
}>()

const { t } = useI18n()
const record = useProblemRecord(() => props.problemKey)
const save = useSaveProblemRecord(() => props.problemKey)
const rootCause = ref('')
const workaround = ref('')
const knownError = ref(false)
const fixChange = ref('')

watch(
  () => record.data.value,
  (saved) => {
    rootCause.value = saved?.rootCause ?? ''
    workaround.value = saved?.workaround ?? ''
    knownError.value = saved?.knownError ?? false
    fixChange.value = saved?.fixChange ?? ''
  },
  { immediate: true },
)

const changeOptions = computed(() => {
  const current = record.data.value?.fixChange ?? null
  return current === null || props.changes.some((change) => change.key === current)
    ? props.changes
    : [{ key: current, label: current }, ...props.changes]
})

const missingWorkaround = computed(() => knownError.value && workaround.value.trim() === '')
const canSave = computed(() => !missingWorkaround.value && !save.isPending.value)

function submit() {
  if (!canSave.value) return
  save.mutate({
    rootCause: rootCause.value.trim(),
    workaround: workaround.value.trim(),
    knownError: knownError.value,
    fixChange: fixChange.value === '' ? null : fixChange.value,
  })
}
</script>

<template>
  <section
    v-if="record.data.value"
    :class="[cardClass, 'space-y-3 p-5']"
    :aria-label="t('problem.record.title')"
  >
    <div>
      <h2 class="text-sm font-semibold">{{ t('problem.record.title') }}</h2>
      <p class="mt-1 text-xs text-slate-500 dark:text-slate-400">{{ t('problem.record.lead') }}</p>
    </div>
    <form class="space-y-3" @submit.prevent="submit">
      <div class="space-y-1">
        <label for="problem-root-cause" class="block text-xs font-medium">
          {{ t('problem.record.rootCause') }}
        </label>
        <textarea
          id="problem-root-cause"
          v-model="rootCause"
          rows="3"
          :maxlength="PROBLEM_RECORD_LIMIT"
          :class="inputClass"
        />
      </div>
      <div class="space-y-1">
        <label for="problem-workaround" class="block text-xs font-medium">
          {{ t('problem.record.workaround') }}
        </label>
        <textarea
          id="problem-workaround"
          v-model="workaround"
          rows="3"
          :maxlength="PROBLEM_RECORD_LIMIT"
          :class="inputClass"
        />
      </div>
      <label class="flex items-start gap-2 text-sm">
        <input v-model="knownError" type="checkbox" class="mt-1" />
        <span>{{ t('problem.record.knownError') }}</span>
      </label>
      <div class="space-y-1">
        <label for="problem-fix-change" class="block text-xs font-medium">
          {{ t('problem.record.fixChange') }}
        </label>
        <select id="problem-fix-change" v-model="fixChange" :class="inputClass">
          <option value="">{{ t('problem.record.noFixChange') }}</option>
          <option v-for="change in changeOptions" :key="change.key" :value="change.key">
            {{ change.label }}
          </option>
        </select>
        <RouterLink
          v-if="record.data.value?.fixChange"
          :to="`/queue/${record.data.value.fixChange}`"
          class="inline-block text-sm font-medium text-brand-600 hover:underline"
        >
          {{ t('problem.record.openFixChange', { key: record.data.value.fixChange }) }}
        </RouterLink>
      </div>
      <p v-if="missingWorkaround" class="text-xs text-amber-700 dark:text-amber-300">
        {{ t('problem.record.knownErrorNeedsWorkaround') }}
      </p>
      <button type="submit" :class="primaryButtonClass" :disabled="!canSave">
        {{ save.isPending.value ? t('problem.record.saving') : t('problem.record.save') }}
      </button>
      <p v-if="save.isSuccess.value" role="status" class="text-xs text-slate-500">
        {{ t('problem.record.saved') }}
      </p>
      <p v-if="save.isError.value" role="alert" class="text-sm text-red-600 dark:text-red-400">
        {{ t('problem.record.failed') }}
      </p>
    </form>
  </section>
</template>
