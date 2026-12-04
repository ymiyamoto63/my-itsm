<script setup lang="ts">
import { ref } from 'vue'
import { useI18n } from 'vue-i18n'
import { attachmentUrl, formatSize, previewUrl, type Attachment } from './attachments'
import ImageViewer from './ImageViewer.vue'

defineProps<{ attachments: Attachment[] }>()

const { t } = useI18n()
const viewing = ref<Attachment>()
</script>

<template>
  <div v-if="attachments.length > 0">
    <ul :aria-label="t('request.activity.attachments')" class="flex flex-wrap items-end gap-2">
      <li v-for="attachment in attachments" :key="attachment.id" class="max-w-full">
        <button
          v-if="attachment.image"
          type="button"
          :aria-label="t('request.activity.viewImage', { name: attachment.fileName })"
          class="block overflow-hidden rounded-lg border border-slate-200 hover:border-brand-300 dark:border-slate-700"
          @click="viewing = attachment"
        >
          <img
            :src="previewUrl(attachment)"
            :alt="attachment.fileName"
            loading="lazy"
            class="h-28 max-w-60 bg-slate-50 object-cover dark:bg-slate-800"
          />
        </button>
        <a
          v-else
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
    <ImageViewer v-if="viewing" :attachment="viewing" @close="viewing = undefined" />
  </div>
</template>
