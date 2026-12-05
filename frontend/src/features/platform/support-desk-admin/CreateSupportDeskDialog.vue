<script setup lang="ts">
import { computed, ref } from 'vue'
import { useI18n } from 'vue-i18n'
import {
  DialogClose,
  DialogContent,
  DialogDescription,
  DialogOverlay,
  DialogPortal,
  DialogRoot,
  DialogTitle,
  DialogTrigger,
} from 'reka-ui'
import { HttpError } from '@/shared/api/http'
import {
  cardClass,
  inputClass,
  primaryButtonClass,
  secondaryButtonClass,
} from '@/shared/ui/classes'
import { useCreateSupportDesk, type SupportDesk } from '@/features/platform/support-desk'
import DepartmentSelect from './DepartmentSelect.vue'

const emit = defineEmits<{ created: [supportDesk: SupportDesk] }>()

const { t } = useI18n()
const open = ref(false)
const key = ref('')
const name = ref('')
const description = ref('')
const departmentId = ref('')
const createSupportDesk = useCreateSupportDesk()

const keyIsValid = computed(() => /^[A-Z][A-Z0-9]{1,9}$/.test(key.value))
const canSubmit = computed(
  () =>
    keyIsValid.value &&
    name.value.trim() !== '' &&
    departmentId.value !== '' &&
    !createSupportDesk.isPending.value,
)
const errorMessage = computed(() => {
  const error = createSupportDesk.error.value
  if (error === null) return null
  return error instanceof HttpError && error.detail !== undefined
    ? error.detail
    : t('common.saveFailed')
})

function normalizeKey(event: Event) {
  key.value = (event.target as HTMLInputElement).value.toUpperCase().replace(/[^A-Z0-9]/g, '')
}

function submit() {
  createSupportDesk.mutate(
    {
      key: key.value,
      name: name.value.trim(),
      description: description.value.trim(),
      departmentId: departmentId.value,
    },
    {
      onSuccess: (supportDesk) => {
        open.value = false
        key.value = ''
        name.value = ''
        description.value = ''
        departmentId.value = ''
        emit('created', supportDesk)
      },
    },
  )
}
</script>

<template>
  <DialogRoot v-model:open="open">
    <DialogTrigger :class="primaryButtonClass">{{
      t('supportDeskAdmin.newSupportDesk')
    }}</DialogTrigger>
    <DialogPortal>
      <DialogOverlay class="fixed inset-0 z-40 bg-slate-950/40 backdrop-blur-xs" />
      <DialogContent
        :class="[
          cardClass,
          'fixed top-1/2 left-1/2 z-50 w-[calc(100vw-2rem)] max-w-md -translate-x-1/2 -translate-y-1/2 p-6',
        ]"
      >
        <DialogTitle class="text-lg font-semibold">{{
          t('supportDeskAdmin.newSupportDesk')
        }}</DialogTitle>
        <DialogDescription class="mt-1 text-sm text-slate-500 dark:text-slate-400">
          {{ t('supportDeskAdmin.supportDesksLead') }}
        </DialogDescription>
        <form class="mt-5 space-y-4" @submit.prevent="submit">
          <div class="space-y-1.5">
            <label for="support-desk-name" class="block text-sm font-medium">
              {{ t('supportDeskAdmin.name') }}
            </label>
            <input id="support-desk-name" v-model="name" :class="inputClass" required />
          </div>
          <div class="space-y-1.5">
            <label for="support-desk-key" class="block text-sm font-medium">
              {{ t('supportDeskAdmin.key') }}
            </label>
            <input
              id="support-desk-key"
              :value="key"
              :class="[inputClass, 'font-mono uppercase']"
              maxlength="10"
              required
              @input="normalizeKey"
            />
            <p class="text-xs text-slate-500 dark:text-slate-400">
              {{ t('supportDeskAdmin.keyHint') }}
            </p>
          </div>
          <DepartmentSelect id="support-desk-department" v-model="departmentId" />
          <div class="space-y-1.5">
            <label for="support-desk-description" class="block text-sm font-medium">
              {{ t('supportDeskAdmin.description') }}
            </label>
            <textarea
              id="support-desk-description"
              v-model="description"
              rows="2"
              :class="inputClass"
            />
          </div>
          <p
            v-if="errorMessage"
            role="alert"
            class="rounded-lg bg-red-50 px-3 py-2 text-sm text-red-700 dark:bg-red-950/50 dark:text-red-300"
          >
            {{ errorMessage }}
          </p>
          <div class="flex justify-end gap-2 pt-2">
            <DialogClose :class="secondaryButtonClass">{{ t('common.cancel') }}</DialogClose>
            <button type="submit" :class="primaryButtonClass" :disabled="!canSubmit">
              {{ createSupportDesk.isPending.value ? t('common.saving') : t('common.create') }}
            </button>
          </div>
        </form>
      </DialogContent>
    </DialogPortal>
  </DialogRoot>
</template>
