<script setup lang="ts">
import { useI18n } from 'vue-i18n'
import AppIcon from './AppIcon.vue'
import { dismiss, toasts } from './toast'

const { t } = useI18n()
</script>

<template>
  <div
    aria-live="polite"
    class="pointer-events-none fixed inset-x-4 bottom-4 z-50 flex flex-col items-end gap-2 sm:inset-x-auto sm:right-6 sm:bottom-6"
  >
    <div
      v-for="toast in toasts"
      :key="toast.id"
      class="pointer-events-auto flex w-full max-w-sm items-center gap-3 rounded-xl bg-slate-900 px-4 py-3 text-sm text-white shadow-lg dark:bg-slate-100 dark:text-slate-900"
    >
      <AppIcon name="check" class="size-4 shrink-0" />
      <p class="min-w-0 flex-1">{{ toast.message }}</p>
      <button
        type="button"
        class="rounded p-1 text-slate-300 hover:text-white dark:text-slate-600 dark:hover:text-slate-900"
        :aria-label="t('common.close')"
        @click="dismiss(toast.id)"
      >
        <AppIcon name="close" class="size-4" />
      </button>
    </div>
  </div>
</template>
