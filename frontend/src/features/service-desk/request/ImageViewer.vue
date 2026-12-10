<script setup lang="ts">
import { formatSize } from '@/shared/ui/file-size'
import { onMounted, onUnmounted, ref } from 'vue'
import { useI18n } from 'vue-i18n'
import { attachmentUrl, previewUrl, type Attachment } from './attachments'

defineProps<{ attachment: Attachment }>()
const emit = defineEmits<{ close: [] }>()

const { t } = useI18n()
const closeButton = ref<HTMLButtonElement>()

function closeOnEscape(event: KeyboardEvent) {
  if (event.key === 'Escape') emit('close')
}

onMounted(() => {
  window.addEventListener('keydown', closeOnEscape)
  closeButton.value?.focus()
})
onUnmounted(() => {
  window.removeEventListener('keydown', closeOnEscape)
})
</script>

<template>
  <div
    role="dialog"
    aria-modal="true"
    :aria-label="attachment.fileName"
    class="fixed inset-0 z-50 flex flex-col items-center justify-center gap-3 bg-scrim/85 p-4"
  >
    <button
      type="button"
      tabindex="-1"
      :aria-label="t('request.activity.closeImage')"
      class="absolute inset-0 cursor-default"
      @click="emit('close')"
    />
    <img
      :src="previewUrl(attachment)"
      :alt="attachment.fileName"
      class="relative max-h-[80vh] max-w-full rounded-lg bg-paper object-contain shadow-2xl"
    />
    <div
      class="relative flex max-w-full flex-wrap items-center justify-center gap-3 text-sm text-on-accent"
    >
      <span class="truncate font-medium">{{ attachment.fileName }}</span>
      <span class="text-faint">{{ formatSize(attachment.size) }}</span>
      <a
        :href="attachmentUrl(attachment)"
        class="rounded-lg bg-paper/10 px-3 py-1 hover:bg-paper/20"
      >
        {{ t('request.activity.download') }}
      </a>
      <button
        ref="closeButton"
        type="button"
        class="rounded-lg bg-paper/10 px-3 py-1 hover:bg-paper/20"
        @click="emit('close')"
      >
        {{ t('request.activity.closeImage') }}
      </button>
    </div>
  </div>
</template>
