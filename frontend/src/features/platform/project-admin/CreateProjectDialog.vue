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
import { useCreateProject, type Project } from '@/features/platform/project'

const emit = defineEmits<{ created: [project: Project] }>()

const { t } = useI18n()
const open = ref(false)
const key = ref('')
const name = ref('')
const description = ref('')
const createProject = useCreateProject()

const keyIsValid = computed(() => /^[A-Z][A-Z0-9]{1,9}$/.test(key.value))
const canSubmit = computed(
  () => keyIsValid.value && name.value.trim() !== '' && !createProject.isPending.value,
)
const errorMessage = computed(() => {
  const error = createProject.error.value
  if (error === null) return null
  return error instanceof HttpError && error.detail !== undefined
    ? error.detail
    : t('common.saveFailed')
})

function normalizeKey(event: Event) {
  key.value = (event.target as HTMLInputElement).value.toUpperCase().replace(/[^A-Z0-9]/g, '')
}

function submit() {
  createProject.mutate(
    { key: key.value, name: name.value.trim(), description: description.value.trim() },
    {
      onSuccess: (project) => {
        open.value = false
        key.value = ''
        name.value = ''
        description.value = ''
        emit('created', project)
      },
    },
  )
}
</script>

<template>
  <DialogRoot v-model:open="open">
    <DialogTrigger :class="primaryButtonClass">{{ t('projectAdmin.newProject') }}</DialogTrigger>
    <DialogPortal>
      <DialogOverlay class="fixed inset-0 z-40 bg-slate-950/40 backdrop-blur-xs" />
      <DialogContent
        :class="[
          cardClass,
          'fixed top-1/2 left-1/2 z-50 w-[calc(100vw-2rem)] max-w-md -translate-x-1/2 -translate-y-1/2 p-6',
        ]"
      >
        <DialogTitle class="text-lg font-semibold">{{ t('projectAdmin.newProject') }}</DialogTitle>
        <DialogDescription class="mt-1 text-sm text-slate-500 dark:text-slate-400">
          {{ t('projectAdmin.projectsLead') }}
        </DialogDescription>
        <form class="mt-5 space-y-4" @submit.prevent="submit">
          <div class="space-y-1.5">
            <label for="project-name" class="block text-sm font-medium">
              {{ t('projectAdmin.name') }}
            </label>
            <input id="project-name" v-model="name" :class="inputClass" required />
          </div>
          <div class="space-y-1.5">
            <label for="project-key" class="block text-sm font-medium">
              {{ t('projectAdmin.key') }}
            </label>
            <input
              id="project-key"
              :value="key"
              :class="[inputClass, 'font-mono uppercase']"
              maxlength="10"
              required
              @input="normalizeKey"
            />
            <p class="text-xs text-slate-500 dark:text-slate-400">
              {{ t('projectAdmin.keyHint') }}
            </p>
          </div>
          <div class="space-y-1.5">
            <label for="project-description" class="block text-sm font-medium">
              {{ t('projectAdmin.description') }}
            </label>
            <textarea id="project-description" v-model="description" rows="2" :class="inputClass" />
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
              {{ createProject.isPending.value ? t('common.saving') : t('common.create') }}
            </button>
          </div>
        </form>
      </DialogContent>
    </DialogPortal>
  </DialogRoot>
</template>
