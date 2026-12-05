<script setup lang="ts">
import { computed, useId } from 'vue'
import { useI18n } from 'vue-i18n'
import { inputClass } from '@/shared/ui/classes'
import { CHECKED, checkedValue, choicesOf, toggledChoice } from '@/features/platform/support-desk'
import {
  emptyValues,
  SUMMARY,
  visibleFields,
  type FormFieldShape,
  type RequestFormValues,
} from './request-form'

const {
  fields,
  disabled,
  missing = new Set<string>(),
} = defineProps<{
  fields: FormFieldShape[]
  disabled?: boolean
  missing?: Set<string>
}>()
const values = defineModel<RequestFormValues>({ default: emptyValues })

const { t } = useI18n()
const id = useId()
const shown = computed(() => visibleFields(fields, values.value.answers))

function fieldClass(key: string) {
  return [inputClass, missing.has(key) ? 'border-red-500 focus:border-red-500' : '']
}
</script>

<template>
  <div class="space-y-5">
    <div class="space-y-1.5">
      <label :for="`${id}-summary`" class="block text-sm font-medium" data-test="form-label">
        {{ t('portal.summary') }} <span class="text-red-600">*</span>
      </label>
      <input
        :id="`${id}-summary`"
        v-model="values.summary"
        :class="fieldClass(SUMMARY)"
        :disabled="disabled"
        :aria-invalid="missing.has(SUMMARY)"
        maxlength="255"
      />
      <p v-if="missing.has(SUMMARY)" class="text-xs text-red-600">{{ t('portal.required') }}</p>
    </div>
    <div class="space-y-1.5">
      <label :for="`${id}-details`" class="block text-sm font-medium" data-test="form-label">
        {{ t('portal.details') }}
      </label>
      <textarea
        :id="`${id}-details`"
        v-model="values.details"
        rows="4"
        :class="inputClass"
        :disabled="disabled"
        maxlength="10000"
      />
    </div>
    <div v-for="field in shown" :key="field.key" class="space-y-1.5">
      <label :for="`${id}-${field.key}`" class="block text-sm font-medium" data-test="form-label">
        {{ field.label || t('portal.untitledField') }}
        <span v-if="field.required" class="text-red-600">*</span>
      </label>
      <textarea
        v-if="field.kind === 'LONG_TEXT'"
        :id="`${id}-${field.key}`"
        v-model="values.answers[field.key]"
        rows="4"
        :class="fieldClass(field.key)"
        :disabled="disabled"
        :aria-invalid="missing.has(field.key)"
        maxlength="10000"
      />
      <select
        v-else-if="field.kind === 'SELECT'"
        :id="`${id}-${field.key}`"
        v-model="values.answers[field.key]"
        :class="fieldClass(field.key)"
        :disabled="disabled"
        :aria-invalid="missing.has(field.key)"
      >
        <option :value="undefined" disabled>{{ t('portal.selectPlaceholder') }}</option>
        <option v-for="option in field.options" :key="option" :value="option">{{ option }}</option>
      </select>
      <div
        v-else-if="field.kind === 'MULTI_SELECT'"
        :id="`${id}-${field.key}`"
        role="group"
        :aria-label="field.label"
        :aria-invalid="missing.has(field.key)"
        class="flex flex-wrap gap-x-4 gap-y-2"
      >
        <label
          v-for="option in field.options"
          :key="option"
          class="flex items-center gap-2 text-sm"
        >
          <input
            type="checkbox"
            class="size-4 rounded border-slate-300 dark:border-slate-600"
            :checked="choicesOf(values.answers[field.key] ?? '').includes(option)"
            :disabled="disabled"
            @change="
              values.answers[field.key] = toggledChoice(
                values.answers[field.key] ?? '',
                option,
                field.options,
              )
            "
          />
          {{ option }}
        </label>
      </div>
      <input
        v-else-if="field.kind === 'DATE'"
        :id="`${id}-${field.key}`"
        v-model="values.answers[field.key]"
        type="date"
        :class="fieldClass(field.key)"
        :disabled="disabled"
        :aria-invalid="missing.has(field.key)"
      />
      <input
        v-else-if="field.kind === 'NUMBER'"
        :id="`${id}-${field.key}`"
        v-model="values.answers[field.key]"
        inputmode="decimal"
        :class="fieldClass(field.key)"
        :disabled="disabled"
        :aria-invalid="missing.has(field.key)"
        maxlength="30"
      />
      <div v-else-if="field.kind === 'CHECKBOX'">
        <input
          :id="`${id}-${field.key}`"
          type="checkbox"
          :checked="values.answers[field.key] === CHECKED"
          class="size-4 rounded border-slate-300 dark:border-slate-600"
          :disabled="disabled"
          :aria-invalid="missing.has(field.key)"
          @change="values.answers[field.key] = checkedValue($event)"
        />
      </div>
      <input
        v-else
        :id="`${id}-${field.key}`"
        v-model="values.answers[field.key]"
        :class="fieldClass(field.key)"
        :disabled="disabled"
        :aria-invalid="missing.has(field.key)"
        maxlength="255"
      />
      <p v-if="missing.has(field.key)" class="text-xs text-red-600">{{ t('portal.required') }}</p>
    </div>
  </div>
</template>
