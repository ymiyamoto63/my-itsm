<script setup lang="ts">
import { ref } from 'vue'
import { useI18n } from 'vue-i18n'
import { CHECKED, checkedValue, choicesOf, toggledChoice } from '@/features/platform/support-desk'
import { useStaff } from '@/features/service-desk/request'
import QueryState from '@/shared/ui/QueryState.vue'
import { cardClass, inputClass } from '@/shared/ui/classes'
import {
  LONG_TEXT_LIMIT,
  SHORT_TEXT_LIMIT,
  useAnswerStaffField,
  useStaffAnswers,
  type StaffAnswer,
} from './api'

const props = defineProps<{ requestKey: string }>()

const { t } = useI18n()
const answers = useStaffAnswers(() => props.requestKey)
const answer = useAnswerStaffField(() => props.requestKey)
const failed = ref<StaffAnswer | null>(null)
const staff = useStaff()

function isListed(id: string) {
  return (staff.data.value ?? []).some((person) => person.id === id)
}

function save(field: StaffAnswer, event: Event) {
  const value = (event.target as HTMLInputElement | HTMLTextAreaElement | HTMLSelectElement).value
  store(field, value)
}

function store(field: StaffAnswer, value: string) {
  if (value === field.value) return
  failed.value = null
  answer.mutate(
    { id: field.id, value },
    {
      onError: () => {
        failed.value = field
      },
    },
  )
}
</script>

<template>
  <QueryState :queries="[answers]">
    <section
      v-if="answers.data.value && answers.data.value.length > 0"
      :class="[cardClass, 'p-4']"
      :aria-labelledby="`staff-fields-${requestKey}`"
    >
      <div class="flex items-baseline justify-between gap-2">
        <h2 :id="`staff-fields-${requestKey}`" class="text-sm font-semibold">
          {{ t('staffField.card.title') }}
        </h2>
        <span v-if="answer.isPending.value" class="text-xs text-slate-500 dark:text-slate-400">
          {{ t('staffField.card.saving') }}
        </span>
      </div>
      <p class="mt-1 text-xs text-slate-500 dark:text-slate-400">{{ t('staffField.card.hint') }}</p>
      <div class="mt-3 space-y-3">
        <div v-for="field in answers.data.value" :key="field.id" class="space-y-1">
          <label :for="`staff-field-${field.id}`" class="block text-xs font-medium">
            {{ field.label }}
          </label>
          <select
            v-if="field.kind === 'SELECT'"
            :id="`staff-field-${field.id}`"
            :value="field.value"
            :class="inputClass"
            @change="save(field, $event)"
          >
            <option value="">{{ t('staffField.card.unset') }}</option>
            <option v-for="option in field.options" :key="option" :value="option">
              {{ option }}
            </option>
          </select>
          <textarea
            v-else-if="field.kind === 'LONG_TEXT'"
            :id="`staff-field-${field.id}`"
            :value="field.value"
            rows="3"
            :maxlength="LONG_TEXT_LIMIT"
            :class="inputClass"
            @change="save(field, $event)"
          />
          <select
            v-else-if="field.kind === 'USER'"
            :id="`staff-field-${field.id}`"
            :value="field.value"
            :class="inputClass"
            @change="save(field, $event)"
          >
            <option value="">{{ t('staffField.card.unset') }}</option>
            <option v-if="field.value && !isListed(field.value)" :value="field.value">
              {{ t('staffField.card.unknownUser') }}
            </option>
            <option v-for="person in staff.data.value" :key="person.id" :value="person.id">
              {{ person.displayName }}
            </option>
          </select>
          <div
            v-else-if="field.kind === 'MULTI_SELECT'"
            :id="`staff-field-${field.id}`"
            role="group"
            :aria-label="field.label"
            class="flex flex-wrap gap-x-4 gap-y-1"
          >
            <label
              v-for="option in field.options"
              :key="option"
              class="flex items-center gap-2 text-sm"
            >
              <input
                type="checkbox"
                class="size-4 rounded border-slate-300 dark:border-slate-600"
                :checked="choicesOf(field.value).includes(option)"
                @change="store(field, toggledChoice(field.value, option, field.options))"
              />
              {{ option }}
            </label>
          </div>
          <input
            v-else-if="field.kind === 'DATE'"
            :id="`staff-field-${field.id}`"
            type="date"
            :value="field.value"
            :class="inputClass"
            @change="save(field, $event)"
          />
          <input
            v-else-if="field.kind === 'NUMBER'"
            :id="`staff-field-${field.id}`"
            :value="field.value"
            inputmode="decimal"
            maxlength="30"
            :class="inputClass"
            @change="save(field, $event)"
          />
          <div v-else-if="field.kind === 'CHECKBOX'">
            <input
              :id="`staff-field-${field.id}`"
              type="checkbox"
              :checked="field.value === CHECKED"
              class="size-4 rounded border-slate-300 dark:border-slate-600"
              @change="store(field, checkedValue($event))"
            />
          </div>
          <input
            v-else
            :id="`staff-field-${field.id}`"
            :value="field.value"
            :maxlength="SHORT_TEXT_LIMIT"
            :class="inputClass"
            @change="save(field, $event)"
          />
        </div>
      </div>
      <p v-if="failed" role="alert" class="mt-2 text-sm text-red-600 dark:text-red-400">
        {{ t('staffField.card.failed', { label: failed.label }) }}
      </p>
    </section>
  </QueryState>
</template>
