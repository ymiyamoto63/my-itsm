<script setup lang="ts">
import { computed, ref, watch } from 'vue'
import { useI18n } from 'vue-i18n'
import { fieldKinds, hasOptions } from '@/features/platform/support-desk'
import QueryState from '@/shared/ui/QueryState.vue'
import {
  cardClass,
  inputClass,
  primaryButtonClass,
  quietButtonClass,
  secondaryButtonClass,
} from '@/shared/ui/classes'
import { MAX_FIELDS, useReplaceStaffFields, useStaffFields } from './api'
import {
  draftsFrom,
  newDraft,
  problemsOf,
  toBodies,
  type StaffFieldDraft,
} from './staff-field-draft'

const props = defineProps<{ supportDeskKey: string }>()

const { t } = useI18n()
const fields = useStaffFields(() => props.supportDeskKey)
const replace = useReplaceStaffFields(() => props.supportDeskKey)
const drafts = ref<StaffFieldDraft[]>([])
const problems = computed(() => problemsOf(drafts.value))
const full = computed(() => drafts.value.length >= MAX_FIELDS)

watch(
  () => fields.data.value,
  (data) => {
    if (data) drafts.value = draftsFrom(data)
  },
  { immediate: true },
)

function add() {
  replace.reset()
  drafts.value.push(newDraft())
}

function move(index: number, offset: -1 | 1) {
  const moving = drafts.value[index]
  const target = index + offset
  if (moving === undefined || target < 0 || target >= drafts.value.length) return
  drafts.value.splice(index, 1)
  drafts.value.splice(target, 0, moving)
}

function remove(index: number) {
  drafts.value.splice(index, 1)
}

function save() {
  if (problems.value.length > 0) return
  replace.mutate(toBodies(drafts.value))
}
</script>

<template>
  <section class="space-y-4">
    <p class="text-sm text-slate-500 dark:text-slate-400">{{ t('staffField.lead') }}</p>
    <QueryState :queries="[fields]">
      <form :class="[cardClass, 'space-y-4 p-5']" @submit.prevent="save">
        <p v-if="drafts.length === 0" class="text-sm text-slate-500 dark:text-slate-400">
          {{ t('staffField.empty') }}
        </p>
        <ol class="space-y-3">
          <li
            v-for="(draft, index) in drafts"
            :key="draft.clientId"
            data-test="staff-field-row"
            class="rounded-xl border border-slate-200 p-4 dark:border-slate-800"
          >
            <div class="grid gap-3 sm:grid-cols-[minmax(0,1fr)_10rem_auto] sm:items-end">
              <div class="space-y-1">
                <label :for="`${draft.clientId}-label`" class="block text-xs font-medium">
                  {{ t('staffField.label') }}
                </label>
                <input
                  :id="`${draft.clientId}-label`"
                  v-model="draft.label"
                  maxlength="100"
                  :class="inputClass"
                />
              </div>
              <div class="space-y-1">
                <label :for="`${draft.clientId}-kind`" class="block text-xs font-medium">
                  {{ t('staffField.kind') }}
                </label>
                <select :id="`${draft.clientId}-kind`" v-model="draft.kind" :class="inputClass">
                  <option v-for="kind in fieldKinds" :key="kind" :value="kind">
                    {{ t(`supportDeskAdmin.kinds.${kind}`) }}
                  </option>
                </select>
              </div>
              <div class="flex items-center gap-1">
                <button
                  type="button"
                  :class="quietButtonClass"
                  :disabled="index === 0"
                  :aria-label="t('staffField.moveUp', { label: draft.label })"
                  @click="move(index, -1)"
                >
                  ↑
                </button>
                <button
                  type="button"
                  :class="quietButtonClass"
                  :disabled="index === drafts.length - 1"
                  :aria-label="t('staffField.moveDown', { label: draft.label })"
                  @click="move(index, 1)"
                >
                  ↓
                </button>
                <button
                  type="button"
                  :class="quietButtonClass"
                  :aria-label="t('staffField.remove', { label: draft.label })"
                  @click="remove(index)"
                >
                  ✕
                </button>
              </div>
            </div>
            <div v-if="hasOptions(draft.kind)" class="mt-3 space-y-1">
              <label :for="`${draft.clientId}-options`" class="block text-xs font-medium">
                {{ t('staffField.options') }}
              </label>
              <textarea
                :id="`${draft.clientId}-options`"
                v-model="draft.optionsText"
                rows="3"
                :class="inputClass"
              />
            </div>
          </li>
        </ol>
        <p v-if="full" class="text-sm text-slate-500 dark:text-slate-400">
          {{ t('staffField.full', { count: MAX_FIELDS }) }}
        </p>
        <button v-else type="button" :class="secondaryButtonClass" @click="add">
          {{ t('staffField.add') }}
        </button>
        <ul v-if="problems.length > 0" class="space-y-1 text-sm text-amber-700 dark:text-amber-300">
          <li v-for="problem in problems" :key="problem">
            {{ t(`staffField.problems.${problem}`) }}
          </li>
        </ul>
        <p class="text-xs text-slate-500 dark:text-slate-400">{{ t('staffField.removeHint') }}</p>
        <div class="flex items-center gap-3">
          <button
            type="submit"
            :class="primaryButtonClass"
            :disabled="replace.isPending.value || problems.length > 0"
          >
            {{ replace.isPending.value ? t('staffField.saving') : t('staffField.save') }}
          </button>
          <p
            v-if="replace.isSuccess.value"
            role="status"
            class="text-sm text-emerald-700 dark:text-emerald-300"
          >
            {{ t('staffField.saved') }}
          </p>
          <p
            v-if="replace.isError.value"
            role="alert"
            class="text-sm text-red-600 dark:text-red-400"
          >
            {{ t('staffField.failed') }}
          </p>
        </div>
      </form>
    </QueryState>
  </section>
</template>
