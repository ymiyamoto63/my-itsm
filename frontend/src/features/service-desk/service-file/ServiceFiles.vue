<script setup lang="ts">
import { computed, ref } from 'vue'
import { useI18n } from 'vue-i18n'
import { isStaff, useCurrentUser } from '@/features/platform/auth'
import { formatDateTime } from '@/features/service-desk/request'
import { formatSize } from '@/shared/ui/file-size'
import { HttpError } from '@/shared/api/http'
import { cardClass, quietButtonClass, secondaryButtonClass } from '@/shared/ui/classes'
import { confirmAction } from '@/shared/ui/confirm'
import { notify } from '@/shared/ui/toast'
import { fileUrl, useDeleteServiceFile, useServiceFiles, type ServiceFile } from './api'
import ServiceFileForm from './ServiceFileForm.vue'

const props = defineProps<{ itServiceKey: string }>()

const { t } = useI18n()
const user = useCurrentUser()
const files = useServiceFiles(() => props.itServiceKey)
const deleteFile = useDeleteServiceFile(() => props.itServiceKey)
const adding = ref(false)

const staff = computed(() => {
  const current = user.data.value
  return current !== undefined && current !== null && isStaff(current.role)
})
const shown = computed(() => files.data.value ?? [])
const deleteError = computed(() => {
  const failure = deleteFile.error.value
  if (failure === null) return null
  return failure instanceof HttpError && failure.detail !== undefined
    ? failure.detail
    : t('common.saveFailed')
})

function expired(file: ServiceFile) {
  return file.expiresAt !== null && new Date(file.expiresAt).getTime() <= Date.now()
}

function stateClass(file: ServiceFile) {
  if (file.state === 'PUBLISHED') return 'bg-success-soft text-success-strong'
  if (file.state === 'AWAITING_APPROVAL') return 'bg-warning-soft text-warning-strong'
  return 'bg-sunken text-muted'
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
      notify(t('common.deleted', { name: file.title }))
    },
  })
}
</script>

<template>
  <section v-if="staff || shown.length > 0" :aria-labelledby="`service-files-${itServiceKey}`">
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
    <ul v-else :class="[cardClass, 'mt-3 divide-y divide-line']">
      <li v-for="file in shown" :key="file.id" class="flex flex-wrap items-start gap-3 px-5 py-4">
        <span class="min-w-0 flex-1">
          <a
            :href="fileUrl(itServiceKey, file)"
            :download="file.fileName"
            class="font-medium text-primary hover:underline"
            >{{ file.title }}</a
          >
          <span class="mt-0.5 block text-sm text-muted">
            {{ file.fileName }} · {{ formatSize(file.size) }}
            <template v-if="file.expiresAt">
              · {{ t('serviceFile.expires', { date: formatDateTime(file.expiresAt) }) }}
            </template>
          </span>
          <span v-if="staff" class="mt-1 flex flex-wrap items-center gap-2 text-xs">
            <span class="rounded-full px-2 py-0.5 font-medium" :class="stateClass(file)">
              {{ t(`serviceFile.state.${file.state}`) }}
            </span>
            <span v-if="expired(file)" class="rounded-full bg-sunken px-2 py-0.5 text-secondary">
              {{ t('serviceFile.expired') }}
            </span>
            <span class="text-muted">{{ t(`knowledge.audience.${file.audience}`) }}</span>
            <span v-if="file.uploader" class="text-muted">
              {{ t('serviceFile.uploadedBy', { name: file.uploader }) }}
            </span>
            <RouterLink
              v-if="file.approvalRequest"
              :to="{ name: 'queue-request', params: { requestKey: file.approvalRequest } }"
              class="text-primary hover:underline"
            >
              {{ t('serviceFile.approvalRequest', { key: file.approvalRequest }) }}
            </RouterLink>
          </span>
        </span>
        <button
          v-if="staff"
          type="button"
          :class="[quietButtonClass, 'text-danger']"
          :disabled="deleteFile.isPending.value"
          @click="remove(file)"
        >
          {{ t('common.delete') }}
        </button>
      </li>
    </ul>
  </section>
</template>
