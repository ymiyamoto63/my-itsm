<script setup lang="ts">
import { computed, onUnmounted, watchEffect } from 'vue'
import { useI18n } from 'vue-i18n'
import { inputClass } from '@/shared/ui/classes'
import { newRecordTarget, useServiceAccountSelection } from './api'

const { t } = useI18n()
const selection = useServiceAccountSelection()
const choices = computed(() =>
  selection.data.value?.selected === null ? selection.data.value.choices : [],
)

watchEffect(() => {
  const first = choices.value[0]
  if (
    first !== undefined &&
    !choices.value.some((account) => account.id === newRecordTarget.value)
  ) {
    newRecordTarget.value = first.id
  }
})

onUnmounted(() => {
  newRecordTarget.value = null
})
</script>

<template>
  <div v-if="choices.length > 1" class="space-y-1.5">
    <label for="new-record-service-account" class="block text-sm font-medium">
      {{ t('serviceAccount.target') }}
    </label>
    <select id="new-record-service-account" v-model="newRecordTarget" :class="inputClass">
      <option v-for="account in choices" :key="account.id" :value="account.id">
        {{ account.name }}
      </option>
    </select>
    <p class="text-xs text-slate-500 dark:text-slate-400">{{ t('serviceAccount.targetHint') }}</p>
  </div>
</template>
