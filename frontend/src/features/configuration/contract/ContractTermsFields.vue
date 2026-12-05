<script setup lang="ts">
import { computed, useId, watch } from 'vue'
import { useI18n } from 'vue-i18n'
import { inputClass } from '@/shared/ui/classes'
import { useServiceOffering } from './api'

const props = defineProps<{ serviceId: string }>()
const planId = defineModel<string>('planId', { required: true })
const optionIds = defineModel<string[]>('optionIds', { required: true })

const { t } = useI18n()
const id = useId()
const offering = useServiceOffering(() => props.serviceId)
const plans = computed(() => offering.data.value?.plans ?? [])
const options = computed(() => offering.data.value?.options ?? [])
const included = computed(
  () => plans.value.find((plan) => plan.id === planId.value)?.optionIds ?? [],
)

watch(
  plans,
  (loaded) => {
    if (!loaded.some((plan) => plan.id === planId.value)) planId.value = loaded[0]?.id ?? ''
  },
  { immediate: true },
)
</script>

<template>
  <div class="space-y-2">
    <div class="space-y-1">
      <label :for="`${id}-plan`" class="block text-xs font-medium">{{ t('contract.plan') }}</label>
      <select :id="`${id}-plan`" v-model="planId" :class="inputClass">
        <option v-for="plan in plans" :key="plan.id" :value="plan.id">{{ plan.name }}</option>
      </select>
    </div>
    <fieldset v-if="options.length > 0" class="space-y-1">
      <legend class="text-xs font-medium">{{ t('contract.options') }}</legend>
      <label
        v-for="option in options"
        :key="option.id"
        class="mr-4 inline-flex items-center gap-1.5 text-sm"
      >
        <input
          v-if="included.includes(option.id)"
          type="checkbox"
          checked
          disabled
          :aria-describedby="`${id}-included`"
        />
        <input v-else v-model="optionIds" type="checkbox" :value="option.id" />
        {{ option.name }}
      </label>
      <p :id="`${id}-included`" class="text-xs text-slate-500 dark:text-slate-400">
        {{ t('contract.includedHint') }}
      </p>
    </fieldset>
  </div>
</template>
