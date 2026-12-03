<script setup lang="ts">
import { useI18n } from 'vue-i18n'

const { t } = useI18n()
</script>

<template>
  <main class="flex min-h-dvh items-center justify-center px-4 py-12">
    <div class="w-full max-w-md text-center">
      <p class="text-sm font-semibold tracking-wide text-brand-600">{{ t('app.name') }}</p>
      <h1 class="mt-2 text-2xl font-bold">{{ t('operator.missing.title') }}</h1>
      <p class="mt-3 text-sm text-slate-600 dark:text-slate-300">
        {{ t('operator.missing.lead') }}
      </p>
    </div>
  </main>
</template>
