<script setup lang="ts">
import { useI18n } from 'vue-i18n'
import {
  formatSize,
  MAX_ATTACHMENTS_PER_COMMENT,
  previewUrl,
  type AttachmentDrafts,
} from './attachments'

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
            ? 'border-red-300 bg-red-50 text-red-700 dark:border-red-500/40 dark:bg-red-500/10 dark:text-red-200'
            : 'border-slate-200 bg-slate-50 dark:border-slate-700 dark:bg-slate-800',
        ]"
      >
        <img
          v-if="draft.saved?.image"
          :src="previewUrl(draft.saved)"
          alt=""
          class="size-8 shrink-0 rounded object-cover"
        />
        <span class="truncate font-medium">{{ draft.fileName }}</span>
        <span class="shrink-0 text-slate-500 dark:text-slate-400">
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
          class="shrink-0 rounded px-1 text-slate-500 hover:bg-slate-200 hover:text-slate-800 dark:hover:bg-slate-700"
          :aria-label="t('request.composer.removeAttachment', { name: draft.fileName })"
          @click="attachments.remove(draft.key)"
        >
          ×
        </button>
      </li>
    </ul>
    <p v-if="attachments.tooMany.value" role="alert" class="mt-2 text-sm text-red-600">
      {{ t('request.composer.tooMany', { max: MAX_ATTACHMENTS_PER_COMMENT }) }}
    </p>
  </div>
</template>
