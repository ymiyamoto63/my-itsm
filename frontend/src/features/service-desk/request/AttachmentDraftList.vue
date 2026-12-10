<script setup lang="ts">
import { formatSize } from '@/shared/ui/file-size'
import { useI18n } from 'vue-i18n'
import { MAX_ATTACHMENTS_PER_COMMENT, previewUrl, type AttachmentDrafts } from './attachments'

defineProps<{ attachments: AttachmentDrafts }>()

const { t } = useI18n()
</script>

<template>
  <div v-if="attachments.drafts.value.length > 0">
    <ul :aria-label="t('request.composer.attachments')" class="flex flex-wrap gap-2">
      <li
        v-for="draft in attachments.drafts.value"
        :key="draft.key"
        :class="[
          'flex max-w-full items-center gap-2 rounded-lg border px-2.5 py-1 text-xs',
          draft.problem
            ? 'border-danger-line bg-danger-soft text-danger-strong'
            : 'border-line bg-sunken',
        ]"
      >
        <img
          v-if="draft.saved?.image"
          :src="previewUrl(draft.saved)"
          alt=""
          class="size-8 shrink-0 rounded object-cover"
        />
        <span class="truncate font-medium">{{ draft.fileName }}</span>
        <span class="shrink-0 text-muted">
          {{
            draft.problem
              ? t(`request.composer.problem.${draft.problem}`)
              : draft.saved
                ? formatSize(draft.size)
                : t('request.composer.uploading')
          }}
        </span>
        <button
          type="button"
          class="shrink-0 rounded px-1 text-muted hover:bg-sunken-strong hover:text-ink"
          :aria-label="t('request.composer.removeAttachment', { name: draft.fileName })"
          @click="attachments.remove(draft.key)"
        >
          ×
        </button>
      </li>
    </ul>
    <p v-if="attachments.tooMany.value" role="alert" class="mt-2 text-sm text-danger">
      {{ t('request.composer.tooMany', { max: MAX_ATTACHMENTS_PER_COMMENT }) }}
    </p>
  </div>
</template>
