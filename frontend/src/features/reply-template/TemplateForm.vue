<script setup lang="ts">
import { ref, useId } from 'vue'
import { useI18n } from 'vue-i18n'
import { HttpError } from '@/shared/api/http'
import { inputClass, primaryButtonClass, secondaryButtonClass } from '@/shared/ui/classes'
import { TEMPLATE_BODY_LIMIT, TEMPLATE_NAME_LIMIT, type TemplateBody } from './api'

const props = defineProps<{
  initial: TemplateBody
  saving: boolean
  error: Error | null
}>()
const emit = defineEmits<{ save: [body: TemplateBody]; cancel: [] }>()

const { t } = useI18n()
const id = useId()
const name = ref(props.initial.name)
const body = ref(props.initial.body)

function save() {
  if (name.value.trim() === '' || body.value.trim() === '') return
  emit('save', { name: name.value, body: body.value })
}
</script>

<template>
  <form class="space-y-3" @submit.prevent="save">
    <div class="space-y-1.5">
      <label :for="`${id}-name`" class="block text-sm font-medium">
        {{ t('replyTemplate.name') }}
      </label>
      <input
        :id="`${id}-name`"
        v-model="name"
        required
        :maxlength="TEMPLATE_NAME_LIMIT"
        :class="inputClass"
      />
    </div>
    <div class="space-y-1.5">
      <label :for="`${id}-body`" class="block text-sm font-medium">
        {{ t('replyTemplate.body') }}
      </label>
      <textarea
        :id="`${id}-body`"
        v-model="body"
        required
        rows="6"
        :maxlength="TEMPLATE_BODY_LIMIT"
        :class="[inputClass, 'resize-y']"
      />
    </div>
    <p v-if="error" role="alert" class="text-sm text-red-600">
      {{
        error instanceof HttpError && error.status === 409
          ? t('replyTemplate.duplicate')
          : t('replyTemplate.failed')
      }}
    </p>
    <div class="flex flex-wrap justify-end gap-2">
      <button type="button" :class="secondaryButtonClass" @click="emit('cancel')">
        {{ t('replyTemplate.cancel') }}
      </button>
      <button type="submit" :class="primaryButtonClass" :disabled="saving">
        {{ saving ? t('replyTemplate.saving') : t('replyTemplate.save') }}
      </button>
    </div>
  </form>
</template>
