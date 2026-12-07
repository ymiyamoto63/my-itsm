<script setup lang="ts">
import { useI18n } from 'vue-i18n'
import { cardClass } from '@/shared/ui/classes'
import { useAssistantStatus, useSetAssistant } from './api'

const { t } = useI18n()
const status = useAssistantStatus()
const setAssistant = useSetAssistant()

function toggle(event: Event) {
  setAssistant.mutate((event.target as HTMLInputElement).checked)
}
</script>

<template>
  <section :class="[cardClass, 'space-y-2 p-5']" aria-labelledby="assistant-setting-title">
    <h2 id="assistant-setting-title" class="text-base font-semibold">
      {{ t('assistant.setting.title') }}
    </h2>
    <label class="flex items-center gap-2 text-sm font-medium">
      <input
        type="checkbox"
        :checked="status.data.value?.enabled === true"
        :disabled="status.data.value === undefined || setAssistant.isPending.value"
        @change="toggle"
      />
      {{ t('assistant.setting.enabled') }}
    </label>
    <p class="text-xs text-muted">{{ t('assistant.setting.hint') }}</p>
    <p v-if="status.data.value?.connected === false" class="text-xs text-muted">
      {{ t('assistant.setting.notConnected') }}
    </p>
    <p v-if="setAssistant.error.value" role="alert" class="text-sm text-danger">
      {{ t('assistant.setting.failed') }}
    </p>
  </section>
</template>
