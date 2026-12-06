<script setup lang="ts">
import { computed, ref, watch } from 'vue'
import { useI18n } from 'vue-i18n'
import { StatusBadge, statusCategories } from '@/features/service-desk/request'
import { HttpError } from '@/shared/api/http'
import {
  cardClass,
  inputClass,
  primaryButtonClass,
  quietButtonClass,
  secondaryButtonClass,
} from '@/shared/ui/classes'
import QueryState from '@/shared/ui/QueryState.vue'
import { approvalScopes, useSaveWorkflow, useWorkflow } from './workflow-api'
import {
  addStatus,
  askForApproval,
  canMove,
  draftFrom,
  MAX_APPROVERS,
  MAX_NAME_LENGTH,
  MAX_STATUSES,
  problemsOf,
  unresolvableStatuses,
  removeStatus,
  toggleTransition,
  toInput,
  type WorkflowDraft,
} from './workflow-draft'

const props = defineProps<{ itServiceKey: string }>()

const { t } = useI18n()
const workflow = useWorkflow(() => props.itServiceKey)
const save = useSaveWorkflow(() => props.itServiceKey)

const draft = ref<WorkflowDraft | null>(null)
const baseline = ref('')

watch(
  () => workflow.data.value,
  (current) => {
    if (current === undefined) return
    draft.value = draftFrom(current)
    baseline.value = JSON.stringify(toInput(draft.value))
  },
  { immediate: true },
)

const dirty = computed(
  () => draft.value !== null && JSON.stringify(toInput(draft.value)) !== baseline.value,
)
const problems = computed(() => (draft.value === null ? [] : problemsOf(draft.value)))
const unresolvable = computed(() => (draft.value === null ? [] : unresolvableStatuses(draft.value)))
const canSave = computed(() => dirty.value && problems.value.length === 0 && !save.isPending.value)
const saveError = computed(() => {
  const error = save.error.value
  if (error === null) return null
  if (error instanceof HttpError && error.status === 409) return t('itServiceAdmin.workflow.inUse')
  return error instanceof HttpError && error.detail !== undefined
    ? error.detail
    : t('common.saveFailed')
})

function move(index: number, offset: number) {
  const statuses = draft.value?.statuses
  const target = index + offset
  if (statuses === undefined || target < 0 || target >= statuses.length) return
  const [status] = statuses.splice(index, 1)
  if (status !== undefined) statuses.splice(target, 0, status)
}

function add() {
  if (draft.value === null) return
  addStatus(draft.value, t('itServiceAdmin.workflow.newStatusName'))
}

function submit() {
  if (draft.value === null) return
  save.mutate(toInput(draft.value))
}
</script>

<template>
  <QueryState :queries="[workflow]">
    <form v-if="draft" class="max-w-4xl space-y-6" @submit.prevent="submit">
      <p class="text-sm text-slate-500 dark:text-slate-400">
        {{ t('itServiceAdmin.workflow.lead') }}
      </p>

      <ol class="space-y-3">
        <li
          v-for="(status, index) in draft.statuses"
          :key="status.key"
          data-test="workflow-status"
          :class="[cardClass, 'p-4']"
        >
          <div class="flex flex-wrap items-center gap-3">
            <div class="min-w-48 flex-1">
              <input
                v-model="status.name"
                :maxlength="MAX_NAME_LENGTH"
                :aria-label="t('itServiceAdmin.workflow.statusName', { position: index + 1 })"
                :class="inputClass"
              />
            </div>
            <div class="w-44">
              <select
                v-model="status.category"
                :aria-label="t('itServiceAdmin.workflow.category', { position: index + 1 })"
                :class="inputClass"
              >
                <option v-for="category in statusCategories" :key="category" :value="category">
                  {{ t(`itServiceAdmin.workflow.categories.${category}`) }}
                </option>
              </select>
            </div>
            <label
              class="flex items-center gap-1.5 text-sm"
              :class="status.category === 'WAITING_FOR_SUPPORT' ? '' : 'opacity-40'"
            >
              <input
                v-model="draft.initial"
                type="radio"
                name="initial-status"
                :value="status.key"
                :disabled="status.category !== 'WAITING_FOR_SUPPORT'"
              />
              {{ t('itServiceAdmin.workflow.initial') }}
            </label>
            <div class="ml-auto flex items-center gap-1">
              <button
                type="button"
                :class="quietButtonClass"
                :disabled="index === 0"
                :aria-label="t('itServiceAdmin.moveUp')"
                @click="move(index, -1)"
              >
                ↑
              </button>
              <button
                type="button"
                :class="quietButtonClass"
                :disabled="index === draft.statuses.length - 1"
                :aria-label="t('itServiceAdmin.moveDown')"
                @click="move(index, 1)"
              >
                ↓
              </button>
              <button
                type="button"
                :class="quietButtonClass"
                :disabled="draft.statuses.length === 1"
                @click="removeStatus(draft, status.key)"
              >
                {{ t('itServiceAdmin.workflow.remove') }}
              </button>
            </div>
          </div>

          <div class="mt-3 border-t border-slate-100 pt-3 dark:border-slate-800">
            <p v-if="!canMove(status)" class="text-xs text-slate-500 dark:text-slate-400">
              {{ t('itServiceAdmin.workflow.final') }}
            </p>
            <div v-else class="flex flex-wrap items-center gap-2">
              <span class="text-xs text-slate-500 dark:text-slate-400">
                {{ t('itServiceAdmin.workflow.movesTo') }}
              </span>
              <template v-for="target in draft.statuses" :key="target.key">
                <button
                  v-if="target.key !== status.key"
                  type="button"
                  :aria-pressed="status.next.includes(target.key)"
                  :aria-label="
                    t('itServiceAdmin.workflow.transition', {
                      from: status.name,
                      to: target.name,
                    })
                  "
                  class="rounded-full transition"
                  :class="
                    status.next.includes(target.key)
                      ? 'ring-2 ring-brand-500 ring-offset-1 dark:ring-offset-slate-900'
                      : 'opacity-40 grayscale hover:opacity-80'
                  "
                  @click="toggleTransition(status, target.key)"
                >
                  <StatusBadge :status="target" />
                </button>
              </template>
            </div>
          </div>

          <div
            v-if="canMove(status)"
            class="mt-3 border-t border-slate-100 pt-3 dark:border-slate-800"
          >
            <label class="flex items-center gap-2 text-sm">
              <input
                type="checkbox"
                :checked="status.approval !== null"
                @change="askForApproval(status, ($event.target as HTMLInputElement).checked)"
              />
              {{ t('itServiceAdmin.workflow.askForApproval', { name: status.name }) }}
            </label>
            <div
              v-if="status.approval"
              class="mt-3 grid gap-3 sm:grid-cols-2 lg:grid-cols-[2fr_1fr_1fr_1fr_1fr]"
            >
              <div class="space-y-1.5">
                <label :for="`approvers-${status.key}`" class="block text-xs font-medium">
                  {{ t('itServiceAdmin.workflow.approvers') }}
                </label>
                <textarea
                  :id="`approvers-${status.key}`"
                  v-model="status.approval.approvers"
                  rows="2"
                  :placeholder="t('itServiceAdmin.workflow.approversPlaceholder')"
                  :class="inputClass"
                />
              </div>
              <div class="space-y-1.5">
                <label :for="`needed-${status.key}`" class="block text-xs font-medium">
                  {{ t('itServiceAdmin.workflow.needed') }}
                </label>
                <input
                  :id="`needed-${status.key}`"
                  v-model.number="status.approval.needed"
                  type="number"
                  min="1"
                  :max="MAX_APPROVERS"
                  :class="inputClass"
                />
              </div>
              <div class="space-y-1.5">
                <label :for="`approved-${status.key}`" class="block text-xs font-medium">
                  {{ t('itServiceAdmin.workflow.whenApproved') }}
                </label>
                <select
                  :id="`approved-${status.key}`"
                  v-model="status.approval.approved"
                  :class="inputClass"
                >
                  <option value="" disabled>{{ t('itServiceAdmin.workflow.pickStatus') }}</option>
                  <template v-for="target in draft.statuses" :key="target.key">
                    <option v-if="target.key !== status.key" :value="target.key">
                      {{ target.name }}
                    </option>
                  </template>
                </select>
              </div>
              <div class="space-y-1.5">
                <label :for="`declined-${status.key}`" class="block text-xs font-medium">
                  {{ t('itServiceAdmin.workflow.whenDeclined') }}
                </label>
                <select
                  :id="`declined-${status.key}`"
                  v-model="status.approval.declined"
                  :class="inputClass"
                >
                  <option value="" disabled>{{ t('itServiceAdmin.workflow.pickStatus') }}</option>
                  <template v-for="target in draft.statuses" :key="target.key">
                    <option v-if="target.key !== status.key" :value="target.key">
                      {{ target.name }}
                    </option>
                  </template>
                </select>
              </div>
              <div class="space-y-1.5">
                <label :for="`scope-${status.key}`" class="block text-xs font-medium">
                  {{ t('itServiceAdmin.workflow.scope') }}
                </label>
                <select
                  :id="`scope-${status.key}`"
                  v-model="status.approval.scope"
                  :class="inputClass"
                >
                  <option v-for="scope in approvalScopes" :key="scope" :value="scope">
                    {{ t(`itServiceAdmin.workflow.scopes.${scope}`) }}
                  </option>
                </select>
              </div>
              <p class="text-xs text-slate-500 sm:col-span-2 lg:col-span-5 dark:text-slate-400">
                {{ t('itServiceAdmin.workflow.approvalHint', { max: MAX_APPROVERS }) }}
                {{ t('itServiceAdmin.workflow.scopeHint') }}
              </p>
            </div>
          </div>
        </li>
      </ol>

      <button
        type="button"
        :class="secondaryButtonClass"
        :disabled="draft.statuses.length >= MAX_STATUSES"
        @click="add"
      >
        + {{ t('itServiceAdmin.workflow.add') }}
      </button>

      <div class="flex flex-wrap items-center gap-3">
        <button type="submit" :class="primaryButtonClass" :disabled="!canSave">
          {{ save.isPending.value ? t('common.saving') : t('common.save') }}
        </button>
        <span v-if="dirty" class="text-sm text-amber-700 dark:text-amber-400">
          {{ t('common.unsaved') }}
        </span>
        <span
          v-else-if="save.isSuccess.value"
          role="status"
          class="text-sm text-emerald-700 dark:text-emerald-400"
        >
          {{ t('itServiceAdmin.workflow.saved') }}
        </span>
        <ul
          v-if="problems.length > 0"
          class="w-full list-inside list-disc text-sm text-red-600 dark:text-red-400"
        >
          <li v-for="problem in problems" :key="problem">
            {{
              t(`itServiceAdmin.workflow.problems.${problem}`, {
                max: MAX_STATUSES,
                approvers: MAX_APPROVERS,
                names: unresolvable.join('、'),
              })
            }}
          </li>
        </ul>
        <p v-if="saveError" role="alert" class="w-full text-sm text-red-600 dark:text-red-400">
          {{ saveError }}
        </p>
      </div>
    </form>
  </QueryState>
</template>
