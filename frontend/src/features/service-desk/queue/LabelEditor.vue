<script setup lang="ts">
import { computed, ref, useId } from 'vue'
import { useI18n } from 'vue-i18n'
import { inputClass } from '@/shared/ui/classes'
import { useDebounced } from '@/shared/ui/debounced'
import { useLabelSuggestions } from './api'
import { LABEL_MAX_LENGTH, MAX_LABELS, typedLabels, withLabels } from './labels'

const props = defineProps<{ labels: string[]; disabled: boolean }>()
const emit = defineEmits<{ change: [labels: string[]] }>()

const { t } = useI18n()
const id = useId()
const typed = ref('')
const prefix = useDebounced(computed(() => typedLabels(typed.value).at(-1) ?? ''))
const suggestions = useLabelSuggestions(prefix)
const choices = computed(() =>
  (suggestions.data.value ?? []).filter((label) => !props.labels.includes(label)),
)
const refused = ref(false)

function add() {
  const added = typedLabels(typed.value)
  if (added.length === 0) return
  const next = withLabels(props.labels, added)
  refused.value = next === null
  if (next === null) return
  typed.value = ''
  emit('change', next)
}

function remove(label: string) {
  refused.value = false
  emit(
    'change',
    props.labels.filter((each) => each !== label),
  )
}
</script>

<template>
  <div>
    <label :for="id" class="text-xs font-medium text-slate-500 dark:text-slate-400">
      {{ t('queue.labels.title') }}
    </label>
    <ul v-if="labels.length > 0" class="mt-1.5 flex flex-wrap gap-1.5">
      <li
        v-for="label in labels"
        :key="label"
        class="inline-flex items-center gap-1 rounded-full bg-slate-100 py-0.5 pr-1 pl-2.5 text-xs wrap-anywhere text-slate-700 dark:bg-slate-800 dark:text-slate-200"
      >
        {{ label }}
        <button
          type="button"
          class="rounded-full px-1 text-slate-500 hover:bg-slate-200 hover:text-slate-900 disabled:opacity-50 dark:hover:bg-slate-700 dark:hover:text-slate-100"
          :aria-label="t('queue.labels.remove', { label })"
          :disabled="disabled"
          @click="remove(label)"
        >
          ×
        </button>
      </li>
    </ul>
    <input
      :id="id"
      v-model="typed"
      :class="[inputClass, 'mt-1.5']"
      :list="`${id}-suggestions`"
      :placeholder="t('queue.labels.placeholder')"
      :disabled="disabled || labels.length >= MAX_LABELS"
      @keydown.enter.prevent="add"
      @blur="add"
    />
    <datalist :id="`${id}-suggestions`">
      <option v-for="choice in choices" :key="choice" :value="choice" />
    </datalist>
    <p v-if="refused" role="alert" class="mt-1 text-xs text-red-600">
      {{ t('queue.labels.refused', { count: MAX_LABELS, length: LABEL_MAX_LENGTH }) }}
    </p>
  </div>
</template>
