<script setup lang="ts">
import { computed, nextTick, ref, useTemplateRef } from 'vue'
import { useI18n } from 'vue-i18n'
import { isStaff, useCurrentUser } from '@/features/platform/auth'
import { formatDateTime } from '@/features/service-desk/request'
import { formatSize } from '@/shared/ui/file-size'
import { HttpError } from '@/shared/api/http'
import {
  cardClass,
  quietButtonClass,
  secondaryButtonClass,
  tableHeadClass,
} from '@/shared/ui/classes'
import { confirmAction } from '@/shared/ui/confirm'
import { notify } from '@/shared/ui/toast'
import { fileUrl, previewUrl, useDeleteServiceFile, useServiceFiles, type ServiceFile } from './api'
import { newestFirst, nextSort, sortFiles, type FileSort, type SortColumn } from './file-table'
import ServiceFileForm from './ServiceFileForm.vue'

const props = defineProps<{ itServiceKey: string }>()

const { t } = useI18n()
const user = useCurrentUser()
const files = useServiceFiles(() => props.itServiceKey)
const deleteFile = useDeleteServiceFile(() => props.itServiceKey)
const adding = ref(false)
const sort = ref<FileSort>(newestFirst)
const previewing = ref<string | null>(null)
const previewHeading = useTemplateRef<HTMLElement>('previewHeading')

const staff = computed(() => {
  const current = user.data.value
  return current !== undefined && current !== null && isStaff(current.role)
})
const shown = computed(() => sortFiles(files.data.value ?? [], sort.value))
const previewed = computed(() => shown.value.find((file) => file.id === previewing.value))
const columns = computed<SortColumn[]>(() =>
  staff.value
    ? ['title', 'kind', 'fileName', 'size', 'uploadedAt', 'expiresAt', 'state', 'uploader']
    : ['title', 'kind', 'fileName', 'size', 'uploadedAt', 'expiresAt'],
)
const deleteError = computed(() => {
  const failure = deleteFile.error.value
  if (failure === null) return null
  return failure instanceof HttpError && failure.detail !== undefined
    ? failure.detail
    : t('common.saveFailed')
})

function ariaSort(column: SortColumn) {
  return sort.value.column === column ? sort.value.direction : undefined
}

function sortBy(column: SortColumn) {
  sort.value = nextSort(sort.value, column)
}

function expired(file: ServiceFile) {
  return file.expiresAt !== null && new Date(file.expiresAt).getTime() <= Date.now()
}

function stateClass(file: ServiceFile) {
  if (file.state === 'PUBLISHED') return 'bg-success-soft text-success-strong'
  if (file.state === 'AWAITING_APPROVAL') return 'bg-warning-soft text-warning-strong'
  return 'bg-sunken text-muted'
}

async function preview(file: ServiceFile) {
  previewing.value = file.id
  await nextTick()
  previewHeading.value?.focus()
}

async function remove(file: ServiceFile) {
  const confirmed = await confirmAction({
    message: t('serviceFile.deleteConfirm', { title: file.title }),
    action: t('common.delete'),
    destructive: true,
  })
  if (!confirmed) return
  deleteFile.mutate(file.id, {
    onSuccess: () => {
      if (previewing.value === file.id) previewing.value = null
      notify(t('common.deleted', { name: file.title }))
    },
  })
}
</script>

<template>
  <section
    v-if="staff || shown.length > 0"
    :aria-labelledby="`service-files-${itServiceKey}`"
    class="@container"
  >
    <div class="flex flex-wrap items-center justify-between gap-3">
      <h2 :id="`service-files-${itServiceKey}`" class="text-sm font-semibold text-muted">
        {{ t('serviceFile.heading') }}
      </h2>
      <button
        v-if="staff && !adding"
        type="button"
        :class="secondaryButtonClass"
        @click="adding = true"
      >
        {{ t('serviceFile.add') }}
      </button>
    </div>
    <p class="mt-1 text-sm text-muted">{{ t('serviceFile.lead') }}</p>
    <ServiceFileForm
      v-if="adding"
      :it-service-key="itServiceKey"
      class="mt-3"
      @done="adding = false"
    />
    <p v-if="deleteError" role="alert" class="mt-3 text-sm text-danger">{{ deleteError }}</p>
    <p
      v-if="shown.length === 0"
      class="mt-3 rounded-2xl border border-dashed border-line-strong p-6 text-center text-sm text-muted"
    >
      {{ t('serviceFile.empty') }}
    </p>
    <div
      v-else
      :class="[
        'mt-3 grid items-start gap-4',
        previewed ? '@4xl:grid-cols-[minmax(0,3fr)_minmax(0,2fr)]' : '',
      ]"
    >
      <div :class="[cardClass, 'relative min-w-0 overflow-x-auto']">
        <table class="w-full text-sm" :aria-label="t('serviceFile.list')">
          <thead :class="tableHeadClass">
            <tr>
              <th
                v-for="column in columns"
                :key="column"
                :aria-sort="ariaSort(column)"
                class="px-3 py-2 font-normal whitespace-nowrap"
              >
                <button
                  type="button"
                  class="inline-flex items-center gap-1 rounded hover:text-ink"
                  @click="sortBy(column)"
                >
                  {{ t(`serviceFile.column.${column}`) }}
                  <span aria-hidden="true" class="w-3 text-faint">{{
                    ariaSort(column) === 'ascending'
                      ? '▲'
                      : ariaSort(column) === 'descending'
                        ? '▼'
                        : ''
                  }}</span>
                </button>
              </th>
              <th class="px-3 py-2 font-normal">
                <span class="sr-only">{{ t('serviceFile.column.actions') }}</span>
              </th>
            </tr>
          </thead>
          <tbody class="divide-y divide-line">
            <tr
              v-for="file in shown"
              :key="file.id"
              :class="['align-top', file.id === previewing ? 'bg-primary-soft/40' : '']"
            >
              <td class="min-w-40 px-3 py-2 font-medium break-words">{{ file.title }}</td>
              <td class="px-3 py-2 whitespace-nowrap">
                <span class="rounded-full bg-sunken px-2 py-0.5 text-xs text-secondary">
                  {{ t(`serviceFile.kind.${file.kind}`) }}
                </span>
              </td>
              <td class="min-w-36 px-3 py-2 break-all text-secondary">{{ file.fileName }}</td>
              <td class="px-3 py-2 whitespace-nowrap tabular-nums">
                {{ formatSize(file.size) }}
              </td>
              <td class="px-3 py-2 whitespace-nowrap tabular-nums">
                {{ formatDateTime(file.uploadedAt) }}
              </td>
              <td class="px-3 py-2 whitespace-nowrap tabular-nums">
                <template v-if="file.expiresAt">{{ formatDateTime(file.expiresAt) }}</template>
                <span
                  v-if="staff && expired(file)"
                  class="ml-1 rounded-full bg-sunken px-2 py-0.5 text-xs text-secondary"
                >
                  {{ t('serviceFile.expired') }}
                </span>
              </td>
              <template v-if="staff">
                <td class="min-w-24 px-3 py-2">
                  <span
                    class="rounded-full px-2 py-0.5 text-xs font-medium whitespace-nowrap"
                    :class="stateClass(file)"
                  >
                    {{ t(`serviceFile.state.${file.state}`) }}
                  </span>
                  <span class="mt-1 block text-xs text-muted">
                    {{ t(`knowledge.audience.${file.audience}`) }}
                  </span>
                  <RouterLink
                    v-if="file.approvalRequest"
                    :to="{ name: 'queue-request', params: { requestKey: file.approvalRequest } }"
                    class="mt-1 block text-xs text-primary hover:underline"
                  >
                    {{ t('serviceFile.approvalRequest', { key: file.approvalRequest }) }}
                  </RouterLink>
                </td>
                <td class="min-w-24 px-3 py-2 text-secondary">{{ file.uploader }}</td>
              </template>
              <td class="px-3 py-2">
                <div class="flex justify-end gap-1 whitespace-nowrap">
                  <button
                    v-if="file.previewable"
                    type="button"
                    :class="quietButtonClass"
                    :aria-label="t('serviceFile.previewOf', { title: file.title })"
                    :aria-pressed="file.id === previewing"
                    @click="preview(file)"
                  >
                    {{ t('serviceFile.preview') }}
                  </button>
                  <a
                    :href="fileUrl(itServiceKey, file)"
                    :download="file.fileName"
                    :class="quietButtonClass"
                    :aria-label="t('serviceFile.downloadOf', { title: file.title })"
                  >
                    {{ t('serviceFile.download') }}
                  </a>
                  <button
                    v-if="staff"
                    type="button"
                    :class="[quietButtonClass, 'text-danger']"
                    :aria-label="t('serviceFile.deleteOf', { title: file.title })"
                    :disabled="deleteFile.isPending.value"
                    @click="remove(file)"
                  >
                    {{ t('common.delete') }}
                  </button>
                </div>
              </td>
            </tr>
          </tbody>
        </table>
      </div>
      <section
        v-if="previewed"
        :aria-label="t('serviceFile.previewPane', { title: previewed.title })"
        :class="[cardClass, 'flex flex-col overflow-hidden @4xl:sticky @4xl:top-20']"
      >
        <div class="flex items-center gap-2 border-b border-line px-4 py-2">
          <h3
            ref="previewHeading"
            tabindex="-1"
            class="min-w-0 flex-1 truncate text-sm font-semibold"
          >
            {{ previewed.title }}
          </h3>
          <a
            :href="fileUrl(itServiceKey, previewed)"
            :download="previewed.fileName"
            :class="quietButtonClass"
            :aria-label="t('serviceFile.downloadOf', { title: previewed.title })"
          >
            {{ t('serviceFile.download') }}
          </a>
          <button
            type="button"
            :class="quietButtonClass"
            :aria-label="t('serviceFile.closePreview')"
            @click="previewing = null"
          >
            ×
          </button>
        </div>
        <iframe
          :key="previewed.id"
          :src="previewUrl(itServiceKey, previewed)"
          :title="t('serviceFile.previewPane', { title: previewed.title })"
          referrerpolicy="no-referrer"
          class="h-[70vh] w-full bg-surface"
        />
      </section>
    </div>
  </section>
</template>
