<script setup lang="ts">
import { formatSize } from '@/shared/ui/file-size'
import { ref } from 'vue'
import { useI18n } from 'vue-i18n'
import { attachmentUrl, previewUrl, type Attachment } from './attachments'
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
          class="block overflow-hidden rounded-lg border border-line hover:border-primary-line"
          @click="viewing = attachment"
        >
          <img
            :src="previewUrl(attachment)"
            :alt="attachment.fileName"
            loading="lazy"
            class="h-28 max-w-60 bg-sunken object-cover"
          />
        </button>
        <a
          v-else
          :href="attachmentUrl(attachment)"
          class="flex items-center gap-2 rounded-lg border border-line bg-sunken px-2.5 py-1 text-xs hover:border-primary-line hover:bg-primary-soft dark:hover:bg-sunken-strong"
        >
          <span aria-hidden="true">📎</span>
          <span class="truncate font-medium text-primary-strong">{{ attachment.fileName }}</span>
          <span class="shrink-0 text-muted">{{ formatSize(attachment.size) }}</span>
        </a>
      </li>
    </ul>
    <ImageViewer v-if="viewing" :attachment="viewing" @close="viewing = undefined" />
  </div>
</template>
