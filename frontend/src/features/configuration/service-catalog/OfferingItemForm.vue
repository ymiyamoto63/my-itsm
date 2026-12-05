<script setup lang="ts">
import { computed, ref, useId } from 'vue'
import { useI18n } from 'vue-i18n'
import { inputClass, primaryButtonClass, secondaryButtonClass } from '@/shared/ui/classes'
import {
  PLAN_DESCRIPTION_LIMIT,
  PLAN_NAME_LIMIT,
  type PlanBody,
  type ServiceOption,
} from './offering-api'

const props = defineProps<{
  initial: PlanBody
  choices?: ServiceOption[]
  takenNames: string[]
  saving: boolean
  error: string | null
}>()
const emit = defineEmits<{ save: [body: PlanBody]; cancel: [] }>()

const { t } = useI18n()
const id = useId()
const name = ref(props.initial.name)
const description = ref(props.initial.description)
const optionIds = ref<string[]>([...props.initial.optionIds])
const taken = computed(() => props.takenNames.includes(name.value.trim().toLowerCase()))
const canSave = computed(() => name.value.trim() !== '' && !taken.value)

function submit() {
  if (!canSave.value) return
  emit('save', {
    name: name.value.trim(),
    description: description.value.trim(),
    optionIds: (props.choices ?? [])
      .map((choice) => choice.id)
      .filter((choice) => optionIds.value.includes(choice)),
  })
}
</script>

<template>
  <form class="space-y-3" @submit.prevent="submit">
    <div class="space-y-1">
      <label :for="`${id}-name`" class="block text-xs font-medium">
        {{ t('serviceCatalog.offering.name') }}
      </label>
      <input :id="`${id}-name`" v-model="name" :maxlength="PLAN_NAME_LIMIT" :class="inputClass" />
    </div>
    <div class="space-y-1">
      <label :for="`${id}-description`" class="block text-xs font-medium">
        {{ t('serviceCatalog.offering.description') }}
      </label>
      <textarea
        :id="`${id}-description`"
        v-model="description"
        rows="2"
        :maxlength="PLAN_DESCRIPTION_LIMIT"
        :class="inputClass"
      />
    </div>
    <fieldset v-if="choices" class="space-y-1">
      <legend class="text-xs font-medium">{{ t('serviceCatalog.offering.included') }}</legend>
      <p v-if="choices.length === 0" class="text-xs text-slate-500 dark:text-slate-400">
        {{ t('serviceCatalog.offering.noChoices') }}
      </p>
      <label
        v-for="choice in choices"
        :key="choice.id"
        class="mr-4 inline-flex items-center gap-1.5 text-sm"
      >
        <input v-model="optionIds" type="checkbox" :value="choice.id" />
        {{ choice.name }}
      </label>
    </fieldset>
    <p v-if="taken" class="text-sm text-amber-700 dark:text-amber-300">
      {{ t('serviceCatalog.offering.nameTaken') }}
    </p>
    <p v-if="error" role="alert" class="text-sm text-red-600 dark:text-red-400">{{ error }}</p>
    <div class="flex gap-2">
      <button type="submit" :class="primaryButtonClass" :disabled="saving || !canSave">
        {{ saving ? t('serviceCatalog.saving') : t('serviceCatalog.save') }}
      </button>
      <button type="button" :class="secondaryButtonClass" @click="emit('cancel')">
        {{ t('serviceCatalog.cancel') }}
      </button>
    </div>
  </form>
</template>
