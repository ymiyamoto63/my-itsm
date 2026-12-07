<script setup lang="ts">
import { computed, ref, watch } from 'vue'
import { useI18n } from 'vue-i18n'
import { HttpError } from '@/shared/api/http'
import {
  cardClass,
  inputClass,
  primaryButtonClass,
  quietButtonClass,
  secondaryButtonClass,
} from '@/shared/ui/classes'
import {
  requestTypeFieldKinds,
  hasOptions,
  useDeleteRequestType,
  useSaveRequestType,
  workCategories,
  type RequestType,
} from '@/features/platform/it-service'
import RequestFormPreview from './RequestFormPreview.vue'
import {
  conditionChoices,
  draftFrom,
  emptyDraft,
  moveField,
  newField,
  problemsOf,
  toInput,
  GROUP_LIMIT,
  type DraftCondition,
  type FieldDraft,
  type RequestTypeDraft,
} from './request-type-draft'
import { confirmAction } from '@/shared/ui/confirm'
import { notify } from '@/shared/ui/toast'

const props = defineProps<{
  itServiceKey: string
  requestType: RequestType | null
  groups: string[]
}>()
const emit = defineEmits<{ saved: [requestType: RequestType]; deleted: [] }>()

const { t } = useI18n()
const save = useSaveRequestType(() => props.itServiceKey)
const deleteType = useDeleteRequestType(() => props.itServiceKey)

function initialDraft(): RequestTypeDraft {
  return props.requestType === null ? emptyDraft() : draftFrom(props.requestType)
}

const draft = ref<RequestTypeDraft>(initialDraft())
const baseline = ref(JSON.stringify(toInput(draft.value)))

watch(
  () => props.requestType,
  () => {
    draft.value = initialDraft()
    baseline.value = JSON.stringify(toInput(draft.value))
    save.reset()
  },
)

const dirty = computed(() => JSON.stringify(toInput(draft.value)) !== baseline.value)
const problems = computed(() => problemsOf(draft.value))
const canSave = computed(() => dirty.value && problems.value.length === 0 && !save.isPending.value)
const saveError = computed(() => {
  const error = save.error.value ?? deleteType.error.value
  if (error === null) return null
  return error instanceof HttpError && error.detail !== undefined
    ? error.detail
    : t('common.saveFailed')
})

function addField() {
  draft.value.fields.push(newField())
}

function conditionValue(condition: DraftCondition | null): string {
  return condition === null ? '' : JSON.stringify([condition.clientId, condition.option])
}

function setCondition(field: FieldDraft, value: string) {
  if (value === '') {
    field.shownWhen = null
    return
  }
  const [clientId, option] = JSON.parse(value) as [string, string]
  field.shownWhen = { clientId, option }
}

function removeField(index: number) {
  draft.value.fields.splice(index, 1)
}

function submit() {
  save.mutate(
    { id: props.requestType?.id ?? null, input: toInput(draft.value) },
    {
      onSuccess: (saved) => {
        baseline.value = JSON.stringify(toInput(draft.value))
        emit('saved', saved)
      },
    },
  )
}

async function remove() {
  const requestType = props.requestType
  if (requestType === null) return
  const confirmed = await confirmAction({
    message: t('itServiceAdmin.confirmDelete'),
    action: t('common.delete'),
    destructive: true,
  })
  if (!confirmed) return
  deleteType.mutate(requestType.id, {
    onSuccess: () => {
      notify(t('common.deleted', { name: requestType.name }))
      emit('deleted')
    },
  })
}
</script>

<template>
  <form class="grid gap-6 xl:grid-cols-[minmax(0,1fr)_20rem]" @submit.prevent="submit">
    <div class="space-y-6">
      <div :class="[cardClass, 'space-y-4 p-5']">
        <div class="space-y-1.5">
          <label for="type-name" class="block text-sm font-medium">
            {{ t('itServiceAdmin.typeName') }}
          </label>
          <input id="type-name" v-model="draft.name" :class="inputClass" />
        </div>
        <div class="space-y-1.5">
          <label for="type-description" class="block text-sm font-medium">
            {{ t('itServiceAdmin.typeDescription') }}
          </label>
          <textarea
            id="type-description"
            v-model="draft.description"
            rows="2"
            :class="inputClass"
          />
        </div>
        <div class="space-y-1.5">
          <label for="type-group" class="block text-sm font-medium">
            {{ t('itServiceAdmin.typeGroup') }}
          </label>
          <input
            id="type-group"
            v-model="draft.group"
            list="type-groups"
            :maxlength="GROUP_LIMIT"
            :class="[inputClass, 'sm:max-w-64']"
          />
          <datalist id="type-groups">
            <option v-for="group in groups" :key="group" :value="group" />
          </datalist>
          <p class="text-xs text-slate-500 dark:text-slate-400">
            {{ t('itServiceAdmin.typeGroupHint') }}
          </p>
        </div>
        <div class="space-y-1.5">
          <label for="type-work-category" class="block text-sm font-medium">
            {{ t('itServiceAdmin.workCategory') }}
          </label>
          <select
            id="type-work-category"
            v-model="draft.workCategory"
            :class="[inputClass, 'sm:max-w-64']"
          >
            <option v-for="category in workCategories" :key="category" :value="category">
              {{ t(`request.workCategory.${category}`) }}
            </option>
          </select>
          <p class="text-xs text-slate-500 dark:text-slate-400">
            {{ t(`itServiceAdmin.workCategoryHint.${draft.workCategory}`) }}
          </p>
          <label v-if="draft.workCategory === 'CHANGE'" class="flex items-start gap-2 pt-1 text-sm">
            <input
              v-model="draft.standardChange"
              data-test="standard-change"
              type="checkbox"
              class="mt-1"
            />
            <span>
              {{ t('itServiceAdmin.standardChange') }}
              <span class="block text-xs text-slate-500 dark:text-slate-400">
                {{ t('itServiceAdmin.standardChangeHint') }}
              </span>
            </span>
          </label>
        </div>
      </div>

      <div :class="[cardClass, 'p-5']">
        <div class="flex items-start justify-between gap-4">
          <div>
            <h3 class="font-semibold">{{ t('itServiceAdmin.fields') }}</h3>
            <p class="mt-1 text-sm text-slate-500 dark:text-slate-400">
              {{ t('itServiceAdmin.fieldsLead') }}
            </p>
          </div>
          <button type="button" :class="[secondaryButtonClass, 'shrink-0']" @click="addField">
            {{ t('itServiceAdmin.addField') }}
          </button>
        </div>
        <ol class="mt-4 space-y-3">
          <li
            v-for="(field, index) in draft.fields"
            :key="field.clientId"
            data-test="field-row"
            class="rounded-xl border border-slate-200 p-4 dark:border-slate-800"
          >
            <div class="grid gap-3 sm:grid-cols-[minmax(0,1fr)_10rem]">
              <div class="space-y-1">
                <label :for="`${field.clientId}-label`" class="block text-xs font-medium">
                  {{ t('itServiceAdmin.fieldLabel') }}
                </label>
                <input
                  :id="`${field.clientId}-label`"
                  v-model="field.label"
                  data-test="field-label"
                  :class="inputClass"
                />
              </div>
              <div class="space-y-1">
                <label :for="`${field.clientId}-kind`" class="block text-xs font-medium">
                  {{ t('itServiceAdmin.fieldKind') }}
                </label>
                <select
                  :id="`${field.clientId}-kind`"
                  v-model="field.kind"
                  data-test="field-kind"
                  :class="inputClass"
                >
                  <option v-for="kind in requestTypeFieldKinds" :key="kind" :value="kind">
                    {{ t(`itServiceAdmin.kinds.${kind}`) }}
                  </option>
                </select>
              </div>
            </div>
            <div v-if="hasOptions(field.kind)" class="mt-3 space-y-1">
              <label :for="`${field.clientId}-options`" class="block text-xs font-medium">
                {{ t('itServiceAdmin.options') }}
              </label>
              <textarea
                :id="`${field.clientId}-options`"
                v-model="field.optionsText"
                data-test="field-options"
                rows="3"
                :class="inputClass"
              />
            </div>
            <div v-if="conditionChoices(draft, index).length > 0" class="mt-3 space-y-1">
              <label :for="`${field.clientId}-condition`" class="block text-xs font-medium">
                {{ t('itServiceAdmin.condition') }}
              </label>
              <select
                :id="`${field.clientId}-condition`"
                :value="conditionValue(field.shownWhen)"
                :class="inputClass"
                @change="setCondition(field, ($event.target as HTMLSelectElement).value)"
              >
                <option value="">{{ t('itServiceAdmin.always') }}</option>
                <option
                  v-for="choice in conditionChoices(draft, index)"
                  :key="conditionValue(choice)"
                  :value="conditionValue(choice)"
                >
                  {{
                    t('itServiceAdmin.shownWhen', { field: choice.label, option: choice.option })
                  }}
                </option>
              </select>
            </div>
            <div class="mt-3 flex items-center justify-between">
              <label class="inline-flex items-center gap-2 text-sm">
                <input
                  v-model="field.required"
                  type="checkbox"
                  data-test="field-required"
                  class="size-4 rounded border-slate-300 accent-brand-600"
                />
                {{ t('itServiceAdmin.required') }}
              </label>
              <div class="flex items-center gap-1">
                <button
                  type="button"
                  :class="quietButtonClass"
                  :disabled="index === 0"
                  :aria-label="t('itServiceAdmin.moveUp')"
                  data-test="move-up"
                  @click="moveField(draft, index, -1)"
                >
                  ↑
                </button>
                <button
                  type="button"
                  :class="quietButtonClass"
                  :disabled="index === draft.fields.length - 1"
                  :aria-label="t('itServiceAdmin.moveDown')"
                  @click="moveField(draft, index, 1)"
                >
                  ↓
                </button>
                <button
                  type="button"
                  :class="[quietButtonClass, 'text-red-600 dark:text-red-400']"
                  @click="removeField(index)"
                >
                  {{ t('itServiceAdmin.removeField') }}
                </button>
              </div>
            </div>
          </li>
        </ol>
      </div>

      <div
        class="sticky bottom-0 -mx-1 flex flex-wrap items-center gap-3 bg-slate-50/90 px-1 py-3 backdrop-blur dark:bg-slate-950/90"
      >
        <button type="submit" :class="primaryButtonClass" :disabled="!canSave">
          {{ save.isPending.value ? t('common.saving') : t('common.save') }}
        </button>
        <button
          v-if="requestType !== null"
          type="button"
          :class="[secondaryButtonClass, 'text-red-600 dark:text-red-400']"
          @click="remove"
        >
          {{ t('common.delete') }}
        </button>
        <span v-if="dirty" class="text-sm text-amber-700 dark:text-amber-400">
          {{ t('common.unsaved') }}
        </span>
        <ul
          v-if="dirty && problems.length > 0"
          class="w-full text-sm text-red-600 dark:text-red-400"
        >
          <li v-for="problem in problems" :key="problem">
            {{ t(`itServiceAdmin.problems.${problem}`) }}
          </li>
        </ul>
        <p v-if="saveError" role="alert" class="w-full text-sm text-red-600 dark:text-red-400">
          {{ saveError }}
        </p>
      </div>
    </div>

    <aside class="xl:sticky xl:top-20 xl:self-start">
      <p class="mb-2 text-xs font-semibold tracking-wide text-slate-500 uppercase">
        {{ t('itServiceAdmin.preview') }}
      </p>
      <div :class="[cardClass, 'p-5']">
        <RequestFormPreview :draft="draft" />
      </div>
    </aside>
  </form>
</template>
