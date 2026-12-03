<script setup lang="ts">
import { computed } from 'vue'
import { useI18n } from 'vue-i18n'
import { inlineInputClass } from '@/shared/ui/classes'
import { useChooseServiceAccount, useServiceAccountSelection } from './api'

const { t } = useI18n()
const selection = useServiceAccountSelection()
const choose = useChooseServiceAccount()
const choices = computed(() => selection.data.value?.choices ?? [])

function change(event: Event) {
  const value = (event.target as HTMLSelectElement).value
  choose.mutate(value === '' ? null : value)
}
</script>

<template>
  <select
    v-if="choices.length > 1"
    :aria-label="t('serviceAccount.switcher')"
    :class="[inlineInputClass, 'min-w-0 max-w-48 py-1.5']"
    :value="selection.data.value?.selected ?? ''"
    :disabled="choose.isPending.value"
    @change="change"
  >
    <option value="">{{ t('serviceAccount.allOfMine') }}</option>
    <option v-for="account in choices" :key="account.id" :value="account.id">
      {{ account.name }}
    </option>
  </select>
</template>
