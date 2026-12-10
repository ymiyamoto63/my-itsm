<script setup lang="ts">
import { onBeforeUnmount, onMounted, ref, useTemplateRef } from 'vue'
import { useI18n } from 'vue-i18n'
import { useRouter } from 'vue-router'
import AppIcon from '@/shared/ui/AppIcon.vue'
import { queueSearch } from '@/features/service-desk/queue'

const { t } = useI18n()
const router = useRouter()
const text = ref('')
const input = useTemplateRef('input')

async function search() {
  const query = text.value.trim()
  if (query === '') return
  await router.push(queueSearch(query))
  text.value = ''
}

function focusOnSlash(event: KeyboardEvent) {
  const target = event.target
  const typing =
    target instanceof HTMLElement &&
    (target.isContentEditable || ['INPUT', 'TEXTAREA', 'SELECT'].includes(target.tagName))
  if (event.key !== '/' || typing || event.metaKey || event.ctrlKey || event.altKey) return
  event.preventDefault()
  input.value?.focus()
}

onMounted(() => {
  window.addEventListener('keydown', focusOnSlash)
})
onBeforeUnmount(() => {
  window.removeEventListener('keydown', focusOnSlash)
})
</script>

<template>
  <form role="search" class="relative hidden w-72 md:block" @submit.prevent="search">
    <AppIcon
      name="search"
      class="pointer-events-none absolute top-1/2 left-3 size-4! -translate-y-1/2 text-faint"
    />
    <input
      ref="input"
      v-model="text"
      type="search"
      :aria-label="t('nav.search.label')"
      :placeholder="t('nav.search.placeholder')"
      class="w-full rounded-lg border border-line bg-sunken/60 py-1.5 pr-10 pl-9 text-sm outline-none transition placeholder:text-muted focus:border-primary focus:bg-surface focus:ring-3 focus:ring-primary/20"
    />
    <kbd
      aria-hidden="true"
      class="pointer-events-none absolute top-1/2 right-2.5 -translate-y-1/2 rounded border border-line px-1.5 font-sans text-xs text-muted"
      >/</kbd
    >
  </form>
</template>
