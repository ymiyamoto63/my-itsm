<script setup lang="ts">
import { computed, ref, watch } from 'vue'
import { useI18n } from 'vue-i18n'
import { cardClass, inputClass, primaryButtonClass } from '@/shared/ui/classes'
import {
  changeResults,
  TEXT_LIMIT,
  useChangeRecord,
  useSaveChangeRecord,
  useSaveChangeReview,
  type ChangeResult,
  type ChangeType,
} from './api'

const props = defineProps<{ changeKey: string; resolved: boolean }>()

const { t } = useI18n()
const record = useChangeRecord(() => props.changeKey)
const save = useSaveChangeRecord(() => props.changeKey)
const saveReview = useSaveChangeReview(() => props.changeKey)
const type = ref<ChangeType>('NORMAL')
const rollbackPlan = ref('')
const result = ref<ChangeResult>('SUCCESS')
const notes = ref('')
const choosableTypes: ChangeType[] = ['NORMAL', 'EMERGENCY']

watch(
  () => record.data.value,
  (saved) => {
    type.value = saved?.type ?? 'NORMAL'
    rollbackPlan.value = saved?.rollbackPlan ?? ''
    result.value = saved?.review?.result ?? 'SUCCESS'
    notes.value = saved?.review?.notes ?? ''
  },
  { immediate: true },
)

const standard = computed(() => record.data.value?.type === 'STANDARD')

const notesNeeded = computed(() => result.value !== 'SUCCESS' && notes.value.trim() === '')

function submitReview() {
  if (notesNeeded.value || saveReview.isPending.value) return
  saveReview.mutate({ result: result.value, notes: notes.value.trim() })
}

function submit() {
  if (save.isPending.value) return
  save.mutate({ type: type.value, rollbackPlan: rollbackPlan.value.trim() })
}
</script>

<template>
  <section
    v-if="record.data.value"
    :class="[cardClass, 'space-y-3 p-5']"
    :aria-label="t('change.record.title')"
  >
    <div>
      <h2 class="text-sm font-semibold">{{ t('change.record.title') }}</h2>
      <p class="mt-1 text-xs text-slate-500 dark:text-slate-400">{{ t('change.record.lead') }}</p>
    </div>
    <form class="space-y-3" @submit.prevent="submit">
      <div class="space-y-1">
        <p v-if="standard" class="block text-xs font-medium">{{ t('change.record.type') }}</p>
        <label v-else for="change-type" class="block text-xs font-medium">
          {{ t('change.record.type') }}
        </label>
        <p v-if="standard" class="text-sm">
          {{ t('change.record.types.STANDARD') }}
          <span class="block text-xs text-slate-500 dark:text-slate-400">
            {{ t('change.record.standardNote') }}
          </span>
        </p>
        <select v-else id="change-type" v-model="type" :class="inputClass">
          <option v-for="choice in choosableTypes" :key="choice" :value="choice">
            {{ t(`change.record.types.${choice}`) }}
          </option>
        </select>
      </div>
      <div class="space-y-1">
        <label for="change-rollback-plan" class="block text-xs font-medium">
          {{ t('change.record.rollbackPlan') }}
        </label>
        <textarea
          id="change-rollback-plan"
          v-model="rollbackPlan"
          rows="3"
          :maxlength="TEXT_LIMIT"
          :class="inputClass"
        />
      </div>
      <button type="submit" :class="primaryButtonClass" :disabled="save.isPending.value">
        {{ save.isPending.value ? t('change.record.saving') : t('change.record.save') }}
      </button>
      <p v-if="save.isSuccess.value" role="status" class="text-xs text-slate-500">
        {{ t('change.record.saved') }}
      </p>
      <p v-if="save.isError.value" role="alert" class="text-sm text-red-600 dark:text-red-400">
        {{ t('change.record.failed') }}
      </p>
    </form>
    <div class="space-y-3 border-t border-slate-200 pt-3 dark:border-slate-700">
      <div>
        <h3 class="text-sm font-semibold">{{ t('change.review.title') }}</h3>
        <p class="mt-1 text-xs text-slate-500 dark:text-slate-400">
          {{ resolved ? t('change.review.lead') : t('change.review.notYet') }}
        </p>
      </div>
      <form v-if="resolved" class="space-y-3" @submit.prevent="submitReview">
        <div class="space-y-1">
          <label for="change-result" class="block text-xs font-medium">
            {{ t('change.review.result') }}
          </label>
          <select id="change-result" v-model="result" :class="inputClass">
            <option v-for="choice in changeResults" :key="choice" :value="choice">
              {{ t(`change.review.results.${choice}`) }}
            </option>
          </select>
        </div>
        <div class="space-y-1">
          <label for="change-review-notes" class="block text-xs font-medium">
            {{ t('change.review.notes') }}
          </label>
          <textarea
            id="change-review-notes"
            v-model="notes"
            rows="3"
            :maxlength="TEXT_LIMIT"
            :class="inputClass"
          />
        </div>
        <p v-if="notesNeeded" class="text-xs text-amber-700 dark:text-amber-300">
          {{ t('change.review.notesNeeded') }}
        </p>
        <button
          type="submit"
          :class="primaryButtonClass"
          :disabled="notesNeeded || saveReview.isPending.value"
        >
          {{ saveReview.isPending.value ? t('change.record.saving') : t('change.review.save') }}
        </button>
        <p v-if="saveReview.isSuccess.value" role="status" class="text-xs text-slate-500">
          {{ t('change.record.saved') }}
        </p>
        <p
          v-if="saveReview.isError.value"
          role="alert"
          class="text-sm text-red-600 dark:text-red-400"
        >
          {{ t('change.record.failed') }}
        </p>
      </form>
    </div>
  </section>
</template>
