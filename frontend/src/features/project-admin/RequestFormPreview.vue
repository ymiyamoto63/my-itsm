<script setup lang="ts">
import { useI18n } from 'vue-i18n'
import { inputClass } from '@/shared/ui/classes'
import { optionsOf, type RequestTypeDraft } from './request-type-draft'

defineProps<{ draft: RequestTypeDraft }>()

const { t } = useI18n()
</script>

<template>
  <div class="space-y-4" aria-hidden="true">
    <div>
      <p class="text-lg font-semibold">{{ draft.name || t('projectAdmin.typeName') }}</p>
      <p v-if="draft.description" class="mt-1 text-sm text-slate-500 dark:text-slate-400">
        {{ draft.description }}
      </p>
    </div>
    <div class="space-y-1.5">
      <p class="text-sm font-medium">
        {{ t('projectAdmin.summary') }} <span class="text-red-600">*</span>
      </p>
      <input :class="inputClass" disabled tabindex="-1" />
    </div>
    <div class="space-y-1.5">
      <p class="text-sm font-medium">{{ t('projectAdmin.details') }}</p>
      <textarea rows="3" :class="inputClass" disabled tabindex="-1" />
    </div>
    <div v-for="field in draft.fields" :key="field.clientId" class="space-y-1.5">
      <p class="text-sm font-medium" data-test="preview-label">
        {{ field.label || t('projectAdmin.fieldLabel') }}
        <span v-if="field.required" class="text-red-600">*</span>
      </p>
      <textarea
        v-if="field.kind === 'LONG_TEXT'"
        rows="3"
        :class="inputClass"
        disabled
        tabindex="-1"
      />
      <select v-else-if="field.kind === 'SELECT'" :class="inputClass" disabled tabindex="-1">
        <option>{{ t('projectAdmin.selectPlaceholder') }}</option>
        <option v-for="option in optionsOf(field)" :key="option">{{ option }}</option>
      </select>
      <input v-else :class="inputClass" disabled tabindex="-1" />
    </div>
  </div>
</template>
