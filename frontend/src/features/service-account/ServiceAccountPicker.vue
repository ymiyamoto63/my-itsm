<script setup lang="ts">
import { computed, watchEffect } from 'vue'
import { inputClass } from '@/shared/ui/classes'
import { useServiceAccountSelection } from './api'

const props = defineProps<{ id: string; label: string; hint: string }>()
const model = defineModel<string | null>({ required: true })

const selection = useServiceAccountSelection()
const choices = computed(() => selection.data.value?.choices ?? [])

watchEffect(() => {
  if (choices.value.some((account) => account.id === model.value)) return
  const selected = selection.data.value?.selected
  model.value =
    choices.value.find((account) => account.id === selected)?.id ??
    choices.value.find((account) => account.isDefault)?.id ??
    choices.value[0]?.id ??
    null
})
</script>

<template>
  <div v-if="choices.length > 1" class="space-y-1.5">
    <label :for="props.id" class="block text-sm font-medium">{{ props.label }}</label>
    <select :id="props.id" v-model="model" :class="inputClass">
      <option v-for="account in choices" :key="account.id" :value="account.id">
        {{ account.name }}
      </option>
    </select>
    <p class="text-xs text-slate-500 dark:text-slate-400">{{ props.hint }}</p>
  </div>
</template>
