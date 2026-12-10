<script setup lang="ts">
import { computed, ref } from 'vue'
import { useI18n } from 'vue-i18n'
import { audiences, useCustomerNames } from '@/features/self-service/knowledge'
import { HttpError } from '@/shared/api/http'
import {
  cardClass,
  inputClass,
  primaryButtonClass,
  secondaryButtonClass,
} from '@/shared/ui/classes'
import { notify } from '@/shared/ui/toast'
import { useUploadServiceFile, type FileAudience } from './api'

const props = defineProps<{ itServiceKey: string }>()
const emit = defineEmits<{ done: [] }>()

const MAX_BYTES = 10 * 1024 * 1024

const { t } = useI18n()
const upload = useUploadServiceFile(() => props.itServiceKey)
const customerNames = useCustomerNames()

const file = ref<File | null>(null)
const title = ref('')
const audience = ref<FileAudience>('CUSTOMERS')
const chosen = ref<string[]>([])
const expiresOn = ref('')

const tooLarge = computed(() => file.value !== null && file.value.size > MAX_BYTES)
const missingCustomers = computed(() => audience.value === 'CUSTOMERS' && chosen.value.length === 0)
const complete = computed(
  () =>
    file.value !== null &&
    file.value.size > 0 &&
    !tooLarge.value &&
    title.value.trim() !== '' &&
    !missingCustomers.value,
)
const error = computed(() => {
  const failure = upload.error.value
  if (failure === null) return null
  return failure instanceof HttpError && failure.detail !== undefined
    ? failure.detail
    : t('common.saveFailed')
})

function pick(event: Event) {
  const picked = (event.target as HTMLInputElement).files?.[0] ?? null
  file.value = picked
  if (picked !== null && title.value.trim() === '') {
    title.value = picked.name.replace(/\.[^.]+$/, '')
  }
}

function submit() {
  const picked = file.value
  if (picked === null) return
  upload.mutate(
    {
      file: picked,
      title: title.value.trim(),
      audience: audience.value,
      customers: customerNames.value
        .filter((choice) => chosen.value.includes(choice.id))
        .map((choice) => ({ kind: choice.kind, id: choice.id })),
      expiresAt:
        expiresOn.value === '' ? null : new Date(`${expiresOn.value}T23:59:59`).toISOString(),
    },
    {
      onSuccess: (saved) => {
        notify(
          saved.state === 'PUBLISHED'
            ? t('serviceFile.form.published', { title: saved.title })
            : t('serviceFile.form.awaiting', { title: saved.title, key: saved.approvalRequest }),
        )
        emit('done')
      },
    },
  )
}
</script>

<template>
  <form
    :class="[cardClass, 'space-y-4 p-5']"
    :aria-label="t('serviceFile.form.heading')"
    @submit.prevent="submit"
  >
    <div class="space-y-1.5">
      <label for="service-file-file" class="block text-sm font-medium">
        {{ t('serviceFile.form.file') }}
      </label>
      <input id="service-file-file" type="file" class="block text-sm" @change="pick" />
      <p class="text-xs" :class="tooLarge ? 'text-danger' : 'text-muted'">
        {{ t('serviceFile.form.fileHint') }}
      </p>
    </div>
    <div class="space-y-1.5">
      <label for="service-file-title" class="block text-sm font-medium">
        {{ t('serviceFile.form.title') }}
      </label>
      <input id="service-file-title" v-model="title" maxlength="200" :class="inputClass" />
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
    <p v-if="error" role="alert" class="text-sm text-danger">{{ error }}</p>
    <div class="flex flex-wrap gap-2">
      <button
        type="submit"
        :class="primaryButtonClass"
        :disabled="!complete || upload.isPending.value"
      >
        {{ t('serviceFile.form.submit') }}
      </button>
      <button type="button" :class="secondaryButtonClass" @click="emit('done')">
        {{ t('serviceFile.form.cancel') }}
      </button>
    </div>
  </form>
</template>
