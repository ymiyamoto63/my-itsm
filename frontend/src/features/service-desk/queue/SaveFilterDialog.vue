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
import { useSaveFilter, type SavedFilter } from './api'
import type { QueueFilter } from './queue-filter'

const props = defineProps<{ filter: QueueFilter }>()
const emit = defineEmits<{ saved: [filter: SavedFilter] }>()

const { t } = useI18n()
const open = ref(false)
const name = ref('')
const shared = ref(false)
const save = useSaveFilter()

const NAME_LIMIT = 60
const canSubmit = computed(
  () => name.value.trim() !== '' && name.value.trim().length <= NAME_LIMIT && !save.isPending.value,
)
const errorMessage = computed(() => {
  const error = save.error.value
  if (error === null) return null
  return error instanceof HttpError && error.status === 409
    ? t('queue.saved.duplicate')
    : t('common.saveFailed')
})

function submit() {
  save.mutate(
    { id: null, input: { name: name.value.trim(), shared: shared.value, filter: props.filter } },
    {
      onSuccess: (saved) => {
        open.value = false
        name.value = ''
        shared.value = false
        emit('saved', saved)
      },
    },
  )
}
</script>

<template>
  <DialogRoot v-model:open="open">
    <DialogTrigger :class="secondaryButtonClass">{{ t('queue.saved.saveAs') }}</DialogTrigger>
    <DialogPortal>
      <DialogOverlay class="fixed inset-0 z-40 bg-slate-950/40 backdrop-blur-xs" />
      <DialogContent
        :class="[
          cardClass,
          'fixed top-1/2 left-1/2 z-50 w-[calc(100vw-2rem)] max-w-md -translate-x-1/2 -translate-y-1/2 p-6',
        ]"
      >
        <DialogTitle class="text-lg font-semibold">{{ t('queue.saved.saveAs') }}</DialogTitle>
        <DialogDescription class="mt-1 text-sm text-slate-500 dark:text-slate-400">
          {{ t('queue.saved.lead') }}
        </DialogDescription>
        <form class="mt-5 space-y-4" @submit.prevent="submit">
          <div class="space-y-1.5">
            <label for="saved-filter-name" class="block text-sm font-medium">
              {{ t('queue.saved.name') }}
            </label>
            <input
              id="saved-filter-name"
              v-model="name"
              :maxlength="NAME_LIMIT"
              :class="inputClass"
              required
            />
          </div>
          <label class="flex items-center gap-2 text-sm">
            <input v-model="shared" type="checkbox" class="size-4" />
            {{ t('queue.saved.shareWithTeam') }}
          </label>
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
              {{ save.isPending.value ? t('common.saving') : t('common.save') }}
            </button>
          </div>
        </form>
      </DialogContent>
    </DialogPortal>
  </DialogRoot>
</template>
