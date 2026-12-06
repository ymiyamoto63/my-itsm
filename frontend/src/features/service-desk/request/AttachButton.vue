<script setup lang="ts">
import { ref } from 'vue'
import { useI18n } from 'vue-i18n'
import type { AttachmentDrafts } from './attachments'

const props = defineProps<{ attachments: AttachmentDrafts }>()

const { t } = useI18n()
const input = ref<HTMLInputElement>()

function pick(event: Event) {
  const target = event.target as HTMLInputElement
  props.attachments.add(target.files ?? [])
  target.value = ''
}
</script>

<template>
  <div class="contents">
    <input
      ref="input"
      type="file"
      multiple
      class="hidden"
      :aria-label="t('request.composer.attach')"
      @change="pick"
    />
    <button
      type="button"
      class="rounded-lg px-2 py-1 text-sm text-slate-600 hover:bg-slate-100 dark:text-slate-300 dark:hover:bg-slate-800"
      :title="t('request.composer.dropHint')"
      @click="input?.click()"
    >
      📎 {{ t('request.composer.attach') }}
    </button>
  </div>
</template>
