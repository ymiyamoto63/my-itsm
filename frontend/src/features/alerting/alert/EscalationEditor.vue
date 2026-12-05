<script setup lang="ts">
import { computed, ref, watch } from 'vue'
import { useI18n } from 'vue-i18n'
import { useStaff } from '@/features/service-desk/request'
import QueryState from '@/shared/ui/QueryState.vue'
import {
  cardClass,
  inlineInputClass,
  inputClass,
  primaryButtonClass,
  quietButtonClass,
  secondaryButtonClass,
} from '@/shared/ui/classes'
import {
  escalationTargets,
  maxEscalationMinutes,
  maxEscalationSteps,
  useEscalation,
  useSaveEscalation,
  type EscalationStepBody,
} from './api'
import { draftOf, nextStep, problemsOf } from './escalation-draft'

const props = defineProps<{ departmentId: string; departmentName: string; editable: boolean }>()

const { t } = useI18n()
const escalation = useEscalation(() => props.departmentId)
const staff = useStaff()
const save = useSaveEscalation(() => props.departmentId)
const steps = ref<EscalationStepBody[]>([])
const saved = ref(false)

watch(
  () => escalation.data.value,
  (loaded) => {
    if (loaded) steps.value = draftOf(loaded)
  },
  { immediate: true },
)

const problems = computed(() => problemsOf(steps.value))

function addStep() {
  steps.value.push(nextStep(steps.value))
  saved.value = false
}

function removeStep(index: number) {
  steps.value.splice(index, 1)
  saved.value = false
}

function chooseTarget(step: EscalationStepBody) {
  if (step.target !== 'USER') step.userId = null
  saved.value = false
}

function submit() {
  saved.value = false
  save.mutate(steps.value, { onSuccess: () => (saved.value = true) })
}

function personName(id: string | null) {
  return staff.data.value?.find((person) => person.id === id)?.displayName ?? ''
}
</script>

<template>
  <section :class="[cardClass, 'mt-10 space-y-4 p-5']" :aria-label="t('alert.escalation.title')">
    <div>
      <h2 class="text-base font-semibold">{{ t('alert.escalation.title') }}</h2>
      <p class="mt-1 text-sm text-slate-500 dark:text-slate-400">
        {{ t('alert.escalation.lead') }}
      </p>
      <p class="mt-1 text-sm text-slate-500 dark:text-slate-400">
        {{ t('alert.escalation.shared', { department: departmentName }) }}
      </p>
    </div>
    <QueryState :queries="[escalation, staff]">
      <form v-if="editable" class="space-y-4" @submit.prevent="submit">
        <p v-if="steps.length === 0" class="text-sm text-slate-500 dark:text-slate-400">
          {{ t('alert.escalation.none') }}
        </p>
        <ol v-else :aria-label="t('alert.escalation.steps')" class="space-y-3">
          <li
            v-for="(step, index) in steps"
            :key="index"
            class="flex flex-wrap items-end gap-3 rounded-lg border border-slate-200 p-3 dark:border-slate-700"
          >
            <div class="space-y-1.5">
              <label :for="`escalation-minutes-${index}`" class="block text-sm font-medium">
                {{ t('alert.escalation.afterMinutes') }}
              </label>
              <input
                :id="`escalation-minutes-${index}`"
                v-model.number="step.afterMinutes"
                type="number"
                min="1"
                :max="maxEscalationMinutes"
                :class="[inlineInputClass, 'w-28']"
                @input="saved = false"
              />
            </div>
            <div class="min-w-40 flex-1 space-y-1.5">
              <label :for="`escalation-target-${index}`" class="block text-sm font-medium">
                {{ t('alert.escalation.target') }}
              </label>
              <select
                :id="`escalation-target-${index}`"
                v-model="step.target"
                :class="inputClass"
                @change="chooseTarget(step)"
              >
                <option v-for="target in escalationTargets" :key="target" :value="target">
                  {{ t(`alert.escalation.targets.${target}`) }}
                </option>
              </select>
            </div>
            <div v-if="step.target === 'USER'" class="min-w-40 flex-1 space-y-1.5">
              <label :for="`escalation-person-${index}`" class="block text-sm font-medium">
                {{ t('alert.escalation.person') }}
              </label>
              <select
                :id="`escalation-person-${index}`"
                v-model="step.userId"
                :class="inputClass"
                @change="saved = false"
              >
                <option :value="null" disabled>{{ t('alert.escalation.pickPerson') }}</option>
                <option v-for="person in staff.data.value" :key="person.id" :value="person.id">
                  {{ person.displayName }}
                </option>
              </select>
            </div>
            <button
              type="button"
              :class="quietButtonClass"
              :aria-label="t('alert.escalation.remove', { number: index + 1 })"
              @click="removeStep(index)"
            >
              ×
            </button>
          </li>
        </ol>
        <ul
          v-if="problems.length > 0"
          class="list-disc space-y-1 pl-5 text-sm text-amber-700 dark:text-amber-300"
        >
          <li v-for="problem in problems" :key="problem">
            {{
              t(`alert.escalation.problems.${problem}`, {
                count: maxEscalationSteps,
                max: maxEscalationMinutes,
              })
            }}
          </li>
        </ul>
        <div class="flex flex-wrap items-center gap-2">
          <button
            type="button"
            :class="secondaryButtonClass"
            :disabled="steps.length >= maxEscalationSteps"
            @click="addStep"
          >
            {{ t('alert.escalation.add') }}
          </button>
          <button
            type="submit"
            :class="primaryButtonClass"
            :disabled="problems.length > 0 || save.isPending.value"
          >
            {{ t('alert.escalation.save') }}
          </button>
          <span v-if="saved" role="status" class="text-sm text-slate-600 dark:text-slate-300">
            {{ t('alert.escalation.saved') }}
          </span>
        </div>
        <p v-if="save.error.value" role="alert" class="text-sm text-red-600 dark:text-red-400">
          {{ t('common.saveFailed') }}
        </p>
      </form>
      <template v-else>
        <p v-if="steps.length === 0" class="text-sm text-slate-500 dark:text-slate-400">
          {{ t('alert.escalation.none') }}
        </p>
        <ol v-else :aria-label="t('alert.escalation.steps')" class="space-y-1 text-sm">
          <li v-for="(step, index) in steps" :key="index">
            {{
              t('alert.escalation.summary', {
                minutes: step.afterMinutes,
                target:
                  step.target === 'USER'
                    ? personName(step.userId)
                    : t(`alert.escalation.targets.${step.target}`),
              })
            }}
          </li>
        </ol>
      </template>
    </QueryState>
  </section>
</template>
