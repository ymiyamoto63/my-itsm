<script setup lang="ts">
import { onBeforeUnmount, onMounted } from 'vue'
import { useI18n } from 'vue-i18n'
import AppIcon from '@/shared/ui/AppIcon.vue'
import { isToggleShortcut, useAssistantPanel } from './panel'

const { t } = useI18n()
const { open, toggle } = useAssistantPanel()

function onKeydown(event: KeyboardEvent) {
  if (!isToggleShortcut(event)) return
  event.preventDefault()
  toggle()
}

onMounted(() => {
  window.addEventListener('keydown', onKeydown)
})
onBeforeUnmount(() => {
  window.removeEventListener('keydown', onKeydown)
})
</script>

<template>
  <button
    type="button"
    :aria-label="open ? t('assistant.close') : t('assistant.open')"
    :aria-expanded="open"
    aria-controls="assistant-panel"
    aria-keyshortcuts="Control+J Meta+J"
    :title="`${t('assistant.title')} (Ctrl+J / ⌘J)`"
    class="flex size-9 items-center justify-center rounded-full text-secondary transition hover:bg-sunken"
    :class="open ? 'bg-primary-soft text-primary-strong' : ''"
    @click="toggle"
  >
    <AppIcon name="sparkles" />
  </button>
</template>
