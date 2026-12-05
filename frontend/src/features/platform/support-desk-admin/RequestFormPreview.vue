<script setup lang="ts">
import { computed } from 'vue'
import { useI18n } from 'vue-i18n'
import { RequestForm, type FormFieldShape } from '@/features/service-desk/portal'
import { toInput, type RequestTypeDraft } from './request-type-draft'

const props = defineProps<{ draft: RequestTypeDraft }>()

const { t } = useI18n()
const fields = computed<FormFieldShape[]>(() =>
  toInput(props.draft).fields.map((field, index) => ({
    ...field,
    key: props.draft.fields[index]?.clientId ?? String(index),
  })),
)
</script>

<template>
  <div class="space-y-4" inert>
    <div>
      <p class="text-lg font-semibold">{{ draft.name || t('supportDeskAdmin.typeName') }}</p>
      <p v-if="draft.description" class="mt-1 text-sm text-slate-500 dark:text-slate-400">
        {{ draft.description }}
      </p>
    </div>
    <RequestForm :fields="fields" disabled />
  </div>
</template>
