<script setup lang="ts">
import { computed, ref } from 'vue'
import { useI18n } from 'vue-i18n'
import { CHECKED, checkedValue, choicesOf, toggledChoice } from '@/features/platform/it-service'
import { useStaff } from '@/features/service-desk/request'
import ChoiceField, { type Choice } from '@/shared/ui/ChoiceField.vue'
import PersonAvatar from '@/shared/ui/PersonAvatar.vue'
import QueryState from '@/shared/ui/QueryState.vue'
import SideCard from '@/shared/ui/SideCard.vue'
import { inputClass } from '@/shared/ui/classes'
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
const filledCount = computed(
  () => answers.data.value?.filter((field) => field.value.trim() !== '').length ?? 0,
)
const staff = useStaff()

function isListed(id: string) {
  return (staff.data.value ?? []).some((person) => person.id === id)
}

function optionChoices(field: StaffAnswer): Choice<string>[] {
  return [
    { value: null, label: t('staffField.card.unset') },
    ...field.options.map((option) => ({ value: option, label: option })),
  ]
}

function personChoices(field: StaffAnswer): Choice<string>[] {
  const unknown =
    field.value !== '' && !isListed(field.value)
      ? [{ value: field.value, label: t('staffField.card.unknownUser') }]
      : []
  return [
    { value: null, label: t('staffField.card.unset') },
    ...unknown,
    ...(staff.data.value ?? []).map((person) => ({ value: person.id, label: person.displayName })),
  ]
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
    <SideCard
      v-if="answers.data.value && answers.data.value.length > 0"
      :title="t('staffField.card.title')"
      :lead="t('staffField.card.hint')"
      fold-id="staff-fields"
      :summary="
        t('staffField.card.filled', { filled: filledCount, total: answers.data.value.length })
      "
    >
      <template #actions>
        <span v-if="answer.isPending.value" class="text-xs text-muted">
          {{ t('staffField.card.saving') }}
        </span>
      </template>
      <div class="space-y-3">
        <div v-for="field in answers.data.value" :key="field.id" class="space-y-1">
          <label :for="`staff-field-${field.id}`" class="block text-xs font-medium">
            {{ field.label }}
          </label>
          <ChoiceField
            v-if="field.kind === 'SELECT'"
            :id="`staff-field-${field.id}`"
            :label="field.label"
            :model-value="field.value === '' ? null : field.value"
            :choices="optionChoices(field)"
            @update:model-value="(value) => store(field, value ?? '')"
          >
            <template #choice="{ choice }">
              <span :class="['truncate', choice.value === null && 'text-muted']">{{
                choice.label
              }}</span>
            </template>
          </ChoiceField>
          <textarea
            v-else-if="field.kind === 'LONG_TEXT'"
            :id="`staff-field-${field.id}`"
            :value="field.value"
            rows="3"
            :maxlength="LONG_TEXT_LIMIT"
            :class="inputClass"
            @change="save(field, $event)"
          />
          <ChoiceField
            v-else-if="field.kind === 'USER'"
            :id="`staff-field-${field.id}`"
            :label="field.label"
            :model-value="field.value === '' ? null : field.value"
            :choices="personChoices(field)"
            @update:model-value="(value) => store(field, value ?? '')"
          >
            <template #choice="{ choice }">
              <PersonAvatar v-if="choice.value !== null" :name="choice.label" />
              <span :class="['truncate', choice.value === null && 'text-muted']">{{
                choice.label
              }}</span>
            </template>
          </ChoiceField>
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
                class="size-4 rounded border-line-strong"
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
              class="size-4 rounded border-line-strong"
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
      <p v-if="failed" role="alert" class="mt-2 text-sm text-danger">
        {{ t('staffField.card.failed', { label: failed.label }) }}
      </p>
    </SideCard>
  </QueryState>
</template>
