<script setup lang="ts">
import { computed, ref } from 'vue'
import { useI18n } from 'vue-i18n'
import { audiences, useCustomerNames } from '@/features/self-service/knowledge'
import { HttpError } from '@/shared/api/http'
import {
  cardClass,
  inlineInputClass,
  inputClass,
  primaryButtonClass,
  quietButtonClass,
  secondaryButtonClass,
  tableHeadClass,
} from '@/shared/ui/classes'
import { formatSize } from '@/shared/ui/file-size'
import { notify } from '@/shared/ui/toast'
import { fileKinds, useUploadServiceFile, type FileAudience } from './api'
import { addDrafts, MAX_FILES_AT_ONCE, readyToSend, type FileDraft } from './file-drafts'

const props = defineProps<{ itServiceKey: string }>()
const emit = defineEmits<{ done: [] }>()

const { t } = useI18n()
const upload = useUploadServiceFile(() => props.itServiceKey)
const customerNames = useCustomerNames()

const drafts = ref<FileDraft[]>([])
const overflow = ref(false)
const dragging = ref(false)
const sending = ref(false)
const failedName = ref('')
const audience = ref<FileAudience>('CUSTOMERS')
const chosen = ref<string[]>([])
const expiresOn = ref('')
let nextKey = 0

const missingCustomers = computed(() => audience.value === 'CUSTOMERS' && chosen.value.length === 0)
const complete = computed(() => readyToSend(drafts.value) && !missingCustomers.value)
const failure = computed(() => {
  const error = upload.error.value
  if (error === null) return null
  const reason =
    error instanceof HttpError && error.detail !== undefined ? error.detail : t('common.saveFailed')
  return t('serviceFile.form.failedOne', { name: failedName.value, reason })
})

function add(files: Iterable<File>) {
  upload.reset()
  const result = addDrafts(drafts.value, files, () => nextKey++)
  drafts.value = result.drafts
  overflow.value = result.overflow
}

function pick(event: Event) {
  const input = event.target as HTMLInputElement
  add(input.files ?? [])
  input.value = ''
}

function drop(event: DragEvent) {
  dragging.value = false
  add(event.dataTransfer?.files ?? [])
}

function leave(event: DragEvent) {
  const zone = event.currentTarget as HTMLElement
  if (!(event.relatedTarget instanceof Node) || !zone.contains(event.relatedTarget)) {
    dragging.value = false
  }
}

function removeDraft(key: number) {
  drafts.value = drafts.value.filter((draft) => draft.key !== key)
  overflow.value = false
}

async function submit() {
  if (!complete.value || sending.value) return
  sending.value = true
  upload.reset()
  const customers = customerNames.value
    .filter((choice) => chosen.value.includes(choice.id))
    .map((choice) => ({ kind: choice.kind, id: choice.id }))
  const expiresAt =
    expiresOn.value === '' ? null : new Date(`${expiresOn.value}T23:59:59`).toISOString()
  let published = 0
  let awaiting = 0
  for (const draft of [...drafts.value]) {
    failedName.value = draft.file.name
    try {
      const saved = await upload.mutateAsync({
        file: draft.file,
        title: draft.title.trim(),
        kind: draft.kind,
        audience: audience.value,
        customers,
        expiresAt,
      })
      if (saved.state === 'PUBLISHED') published++
      else awaiting++
      drafts.value = drafts.value.filter((each) => each.key !== draft.key)
    } catch {
      break
    }
  }
  sending.value = false
  if (published > 0) notify(t('serviceFile.form.published', { count: published }))
  if (awaiting > 0) notify(t('serviceFile.form.awaiting', { count: awaiting }))
  if (drafts.value.length === 0) emit('done')
}
</script>

<template>
  <form
    :class="[cardClass, 'space-y-4 p-5']"
    :aria-label="t('serviceFile.form.heading')"
    @submit.prevent="submit"
  >
    <div class="space-y-1.5">
      <span class="block text-sm font-medium">{{ t('serviceFile.form.file') }}</span>
      <div
        role="presentation"
        :class="[
          'flex flex-col items-center gap-2 rounded-xl border-2 border-dashed px-4 py-6 text-center text-sm transition',
          dragging ? 'border-primary bg-primary-soft' : 'border-line-strong',
        ]"
        @dragenter.prevent="dragging = true"
        @dragover.prevent="dragging = true"
        @dragleave="leave"
        @drop.prevent="drop"
      >
        <span class="text-muted">{{ t('serviceFile.form.drop') }}</span>
        <label
          :class="[
            secondaryButtonClass,
            'cursor-pointer focus-within:outline-2 focus-within:outline-offset-2 focus-within:outline-primary',
          ]"
        >
          {{ t('serviceFile.form.choose') }}
          <input
            type="file"
            multiple
            class="sr-only"
            :aria-label="t('serviceFile.form.file')"
            @change="pick"
          />
        </label>
        <span class="text-xs text-muted">
          {{ t('serviceFile.form.fileHint', { count: MAX_FILES_AT_ONCE }) }}
        </span>
      </div>
      <p v-if="overflow" role="alert" class="text-xs text-danger">
        {{ t('serviceFile.form.tooMany', { count: MAX_FILES_AT_ONCE }) }}
      </p>
    </div>
    <div v-if="drafts.length > 0" class="relative overflow-x-auto rounded-lg border border-line">
      <table class="w-full text-sm" :aria-label="t('serviceFile.form.chosen')">
        <thead :class="tableHeadClass">
          <tr>
            <th class="px-3 py-2 font-normal">{{ t('serviceFile.column.fileName') }}</th>
            <th class="px-3 py-2 font-normal">{{ t('serviceFile.column.title') }}</th>
            <th class="px-3 py-2 font-normal">{{ t('serviceFile.column.kind') }}</th>
            <th class="px-3 py-2 font-normal">
              <span class="sr-only">{{ t('serviceFile.column.actions') }}</span>
            </th>
          </tr>
        </thead>
        <tbody class="divide-y divide-line">
          <tr v-for="draft in drafts" :key="draft.key" class="align-top">
            <td class="px-3 py-2">
              <span class="block break-all">{{ draft.file.name }}</span>
              <span class="text-xs text-muted">{{ formatSize(draft.file.size) }}</span>
              <span v-if="draft.problem" class="block text-xs text-danger">
                {{ t(`serviceFile.form.problem.${draft.problem}`) }}
              </span>
            </td>
            <td class="w-1/2 px-3 py-2">
              <input
                v-model="draft.title"
                maxlength="200"
                :aria-label="t('serviceFile.form.titleOf', { name: draft.file.name })"
                :class="[inlineInputClass, 'w-full']"
              />
            </td>
            <td class="px-3 py-2">
              <select
                v-model="draft.kind"
                :aria-label="t('serviceFile.form.kindOf', { name: draft.file.name })"
                :class="inlineInputClass"
              >
                <option v-for="kind in fileKinds" :key="kind" :value="kind">
                  {{ t(`serviceFile.kind.${kind}`) }}
                </option>
              </select>
            </td>
            <td class="px-3 py-2 text-right">
              <button
                type="button"
                :class="quietButtonClass"
                :aria-label="t('serviceFile.form.remove', { name: draft.file.name })"
                :disabled="sending"
                @click="removeDraft(draft.key)"
              >
                {{ t('serviceFile.form.removeShort') }}
              </button>
            </td>
          </tr>
        </tbody>
      </table>
    </div>
    <fieldset class="space-y-2">
      <legend class="block text-sm font-medium">{{ t('knowledge.audience.label') }}</legend>
      <label v-for="choice in audiences" :key="choice" class="flex items-start gap-2 text-sm">
        <input
          v-model="audience"
          type="radio"
          name="service-file-audience"
          :value="choice"
          class="mt-0.5"
        />
        <span class="font-medium">{{ t(`knowledge.audience.${choice}`) }}</span>
      </label>
    </fieldset>
    <fieldset v-if="audience === 'CUSTOMERS'" class="space-y-2">
      <legend class="block text-sm font-medium">{{ t('serviceFile.form.customers') }}</legend>
      <div class="max-h-48 space-y-1 overflow-y-auto">
        <label
          v-for="choice in customerNames"
          :key="choice.id"
          class="flex items-center gap-2 text-sm"
        >
          <input v-model="chosen" type="checkbox" :value="choice.id" />
          {{ choice.label }}
        </label>
      </div>
      <p v-if="missingCustomers" class="text-xs text-warning">
        {{ t('knowledge.noCustomers') }}
      </p>
    </fieldset>
    <div class="space-y-1.5">
      <label for="service-file-expires" class="block text-sm font-medium">
        {{ t('serviceFile.form.expiresAt') }}
      </label>
      <input
        id="service-file-expires"
        v-model="expiresOn"
        type="date"
        :class="[inputClass, 'sm:w-48']"
      />
      <p class="text-xs text-muted">{{ t('serviceFile.form.expiresHint') }}</p>
    </div>
    <p class="text-sm text-muted">{{ t('serviceFile.form.approvalNote') }}</p>
    <p v-if="failure" role="alert" class="text-sm text-danger">{{ failure }}</p>
    <div class="flex flex-wrap gap-2">
      <button type="submit" :class="primaryButtonClass" :disabled="!complete || sending">
        {{
          sending
            ? t('serviceFile.form.sending')
            : t('serviceFile.form.submit', { count: drafts.length })
        }}
      </button>
      <button type="button" :class="secondaryButtonClass" @click="emit('done')">
        {{ t('serviceFile.form.cancel') }}
      </button>
    </div>
  </form>
</template>
