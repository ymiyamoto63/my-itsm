<script setup lang="ts">
import { computed } from 'vue'
import { useI18n } from 'vue-i18n'
import { useServiceAccountSelection } from './api'

const props = defineProps<{ serviceAccountId: string }>()

const { t } = useI18n()
const selection = useServiceAccountSelection()
const name = computed(() => {
  const choices = selection.data.value?.choices ?? []
  return choices.length > 1
    ? choices.find((account) => account.id === props.serviceAccountId)?.name
    : undefined
})
</script>

<template>
  <p v-if="name" class="text-xs text-slate-500 dark:text-slate-400">
    {{ t('serviceAccount.belongsTo', { name }) }}
  </p>
</template>
