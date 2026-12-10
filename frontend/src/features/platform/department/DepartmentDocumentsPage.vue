<script setup lang="ts">
import { computed, ref, useTemplateRef } from 'vue'
import { useI18n } from 'vue-i18n'
import { useCurrentUser } from '@/features/platform/auth'
import { HttpError } from '@/shared/api/http'
import AppPage from '@/shared/ui/AppPage.vue'
import EmptyState from '@/shared/ui/EmptyState.vue'
import QueryState from '@/shared/ui/QueryState.vue'
import RelativeTime from '@/shared/ui/RelativeTime.vue'
import { cardClass, inputClass, primaryButtonClass, quietButtonClass } from '@/shared/ui/classes'
import { confirmAction } from '@/shared/ui/confirm'
import { formatSize } from '@/shared/ui/file-size'
import { notify } from '@/shared/ui/toast'
import {
  canShareDocuments,
  documentLink,
  DOCUMENT_MAX_BYTES,
  DOCUMENT_TITLE_LIMIT,
  useAddDocument,
  useDeleteDocument,
  useDepartmentDocuments,
  useDepartments,
  type DepartmentDocument,
} from './api'

const props = defineProps<{ departmentId: string }>()

const { t } = useI18n()
const currentUser = useCurrentUser()
const departments = useDepartments()
const documents = useDepartmentDocuments(() => props.departmentId)
const addition = useAddDocument(() => props.departmentId)
const deletion = useDeleteDocument(() => props.departmentId)

const department = computed(() =>
  departments.data.value?.find((each) => each.id === props.departmentId),
)
const sharing = computed(() => {
  const user = currentUser.data.value
  return (
    department.value !== undefined &&
    user !== null &&
    user !== undefined &&
    canShareDocuments(department.value, user)
  )
})

const title = ref('')
const file = ref<File | null>(null)
const tooLarge = computed(() => (file.value?.size ?? 0) > DOCUMENT_MAX_BYTES)
const picker = useTemplateRef<HTMLInputElement>('picker')

function pick(event: Event) {
  addition.reset()
  file.value = (event.target as HTMLInputElement).files?.[0] ?? null
}

function add() {
  const chosen = file.value
  if (!chosen || tooLarge.value) return
  addition.mutate(
    { file: chosen, title: title.value.trim() },
    {
      onSuccess: (added) => {
        notify(t('department.documents.added', { name: added.title }))
        title.value = ''
        file.value = null
        if (picker.value) picker.value.value = ''
      },
    },
  )
}

async function removeDocument(document: DepartmentDocument) {
  const confirmed = await confirmAction({
    message: t('department.documents.deleteConfirm', { name: document.title }),
    action: t('common.delete'),
    destructive: true,
  })
  if (!confirmed) return
  deletion.mutate(document.id, {
    onSuccess: () => {
      notify(t('common.deleted', { name: document.title }))
    },
  })
}

function addError(error: Error) {
  if (error instanceof HttpError && error.status === 409) return t('department.documents.full')
  if (error instanceof HttpError && error.status === 403) return t('department.documents.forbidden')
  return t('department.documents.failed')
}
</script>

<template>
  <AppPage
    :title="
      department
        ? t('department.documents.titleOf', { name: department.name })
        : t('department.documents.title')
    "
    :lead="t('department.documents.lead')"
    :back="{ to: { name: 'departments' }, label: t('department.title') }"
  >
    <div class="mt-6 space-y-4">
      <form
        v-if="sharing"
        :class="[cardClass, 'space-y-3 p-5']"
        :aria-label="t('department.documents.add')"
        @submit.prevent="add"
      >
        <label class="block space-y-1">
          <span class="text-sm font-medium">{{ t('department.documents.file') }}</span>
          <input ref="picker" type="file" class="block w-full text-sm" @change="pick" />
        </label>
        <label class="block space-y-1">
          <span class="text-sm font-medium">{{ t('department.documents.titleField') }}</span>
          <input
            v-model="title"
            :maxlength="DOCUMENT_TITLE_LIMIT"
            :placeholder="t('department.documents.titleHint')"
            :class="inputClass"
          />
        </label>
        <p class="text-xs text-muted">{{ t('department.documents.hint') }}</p>
        <p v-if="tooLarge" role="alert" class="text-sm text-danger">
          {{ t('department.documents.tooLarge') }}
        </p>
        <p v-else-if="addition.error.value" role="alert" class="text-sm text-danger">
          {{ addError(addition.error.value) }}
        </p>
        <button
          type="submit"
          :class="primaryButtonClass"
          :disabled="!file || tooLarge || addition.isPending.value"
        >
          {{ t('department.documents.add') }}
        </button>
      </form>
      <p v-if="deletion.error.value" role="alert" class="text-sm text-danger">
        {{ t('department.documents.failed') }}
      </p>
      <QueryState :queries="[documents]" :not-found="t('department.documents.notFound')">
        <template v-if="documents.data.value">
          <EmptyState
            v-if="documents.data.value.length === 0"
            :message="t('department.documents.empty')"
          />
          <ul v-else :class="[cardClass, 'divide-y divide-line']">
            <li
              v-for="document in documents.data.value"
              :key="document.id"
              class="flex items-start gap-3 p-4"
            >
              <div class="min-w-0 flex-1">
                <a
                  :href="documentLink(departmentId, document.id)"
                  class="font-medium break-words text-primary-strong underline"
                  >{{ document.title }}</a
                >
                <p class="mt-1 text-xs text-muted">
                  {{ document.fileName }} ・ {{ formatSize(document.size) }} ・
                  <RelativeTime :at="document.uploadedAt" />
                  <template v-if="document.uploadedBy"> ・ {{ document.uploadedBy }}</template>
                </p>
                <p v-if="!document.readable" class="mt-1 text-xs text-warning-strong">
                  {{ t('department.documents.unreadable') }}
                </p>
              </div>
              <button
                v-if="sharing"
                type="button"
                :class="quietButtonClass"
                :aria-label="t('department.documents.deleteLabel', { name: document.title })"
                @click="removeDocument(document)"
              >
                {{ t('common.delete') }}
              </button>
            </li>
          </ul>
        </template>
      </QueryState>
    </div>
  </AppPage>
</template>
