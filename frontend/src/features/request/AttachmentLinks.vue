<script setup lang="ts">
import { useI18n } from 'vue-i18n'
import { attachmentUrl, formatSize, type Attachment } from './attachments'

defineProps<{ attachments: Attachment[] }>()

const { t } = useI18n()
</script>

<template>
  <ul
    v-if="attachments.length > 0"
    :aria-label="t('request.activity.attachments')"
    class="flex flex-wrap gap-2"
  >
    <li v-for="attachment in attachments" :key="attachment.id" class="max-w-full">
      <a
        :href="attachmentUrl(attachment)"
        class="flex items-center gap-2 rounded-lg border border-slate-200 bg-slate-50 px-2.5 py-1 text-xs hover:border-brand-300 hover:bg-brand-50 dark:border-slate-700 dark:bg-slate-800 dark:hover:bg-slate-700"
      >
        <span aria-hidden="true">📎</span>
        <span class="truncate font-medium text-brand-700 dark:text-brand-100">{{
          attachment.fileName
        }}</span>
        <span class="shrink-0 text-slate-500 dark:text-slate-400">{{
          formatSize(attachment.size)
        }}</span>
      </a>
    </li>
  </ul>
</template>
